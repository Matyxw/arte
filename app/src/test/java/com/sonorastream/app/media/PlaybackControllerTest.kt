package com.sonorastream.app.media

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.sonorastream.app.TestFixtures
import com.sonorastream.app.data.local.AppDatabase
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.data.repository.DiaryRepositoryImpl
import com.sonorastream.app.media.dsp.EbuR128AudioProcessor
import com.sonorastream.app.media.dsp.SonicLogoPlayer
import com.sonorastream.app.media.usb.UsbDirectAudioManager
import com.sonorastream.app.widget.Cut33WidgetSnapshotStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class PlaybackControllerTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: AudioPreferencesRepository
    private lateinit var diaryRepo: DiaryRepositoryImpl

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val base = ApplicationProvider.getApplicationContext<Context>()
        context = TestFixtures.dataStoreSafeContext(base)
        db = TestFixtures.inMemoryDb(base)
        prefsRepo = AudioPreferencesRepository(context)
        runBlocking { TestFixtures.resetAudioPreferences(prefsRepo) }
        diaryRepo = DiaryRepositoryImpl(
            diaryDao = db.diaryDao(),
            atrilDao = db.atrilDao(),
            audioPreferencesRepository = prefsRepo,
            ioDispatcher = testDispatcher
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `playQueue before controller connects queues action and starts playing on connect`() = runBlocking {
        val gate = CompletableDeferred<PlayerGateway?>()
        val fakeGateway = FakePlayerGateway()
        val controller = buildController { gate.await() }

        // Invocar playQueue ANTES de que MediaController termine de conectar
        controller.playQueue(listOf(TestFixtures.track1, TestFixtures.track2), startIndex = 0)

        val bufferingSnapshot = controller.playbackState.value
        assertEquals(TestFixtures.track1.id, bufferingSnapshot.currentItem?.id)
        assertEquals(2, bufferingSnapshot.queueItems.size)
        assertTrue(bufferingSnapshot.playWhenReady)
        assertTrue(bufferingSnapshot.isBuffering)
        assertTrue(bufferingSnapshot.isActivelyPlayingOrBuffering)

        // Simular conexión diferida de MediaController
        gate.complete(fakeGateway)

        assertEquals(1, fakeGateway.setMediaItemsCalls)
        assertEquals(1, fakeGateway.prepareCalls)
        assertEquals(1, fakeGateway.playCalls)
        assertEquals(2, fakeGateway.mediaItemCount)
        assertEquals(TestFixtures.track1.streamUrl, fakeGateway.currentMediaItem?.localConfiguration?.uri?.toString())

        // Simular transición real de buffering a playing
        fakeGateway.emitPlaying()
        val playingState = controller.playbackState.value
        assertTrue(playingState.isPlaying)
        assertTrue(playingState.isActivelyPlayingOrBuffering)
        assertFalse(playingState.isBuffering)
    }

    @Test
    fun `togglePlayPause pauses during active buffering and rehydrates if player lost items`() = runBlocking {
        val fakeGateway = FakePlayerGateway()
        val controller = buildController { fakeGateway }

        // Paso 1: Reproduciendo / buffering con playWhenReady = true -> toggle debe pausar
        controller.playQueue(listOf(TestFixtures.radio1), startIndex = 0)
        assertTrue(controller.playbackState.value.isActivelyPlayingOrBuffering)

        controller.togglePlayPause()
        assertEquals(1, fakeGateway.pauseCalls)
        assertFalse(controller.playbackState.value.isActivelyPlayingOrBuffering)

        // Paso 2: Simular player vacío tras pérdida de sesión -> toggle debe rehidratar y reproducir
        fakeGateway.clearMediaItems()
        controller.togglePlayPause()
        assertEquals(2, fakeGateway.setMediaItemsCalls)
        assertEquals(2, fakeGateway.playCalls)
        assertTrue(controller.playbackState.value.isActivelyPlayingOrBuffering)
    }

    @Test
    fun `playbackError propagates visibly and clears cleanly on clearError`() = runBlocking {
        val fakeGateway = FakePlayerGateway()
        val controller = buildController { fakeGateway }

        controller.playQueue(listOf(TestFixtures.radio1), startIndex = 0)
        val exception = PlaybackException(
            "Connection timed out",
            null,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        )
        controller.simulatePlaybackError(exception)

        val errored = controller.playbackState.value
        assertNotNull(errored.playbackError)
        assertFalse(errored.isPlaying)
        assertFalse(errored.isBuffering)
        assertFalse(errored.isActivelyPlayingOrBuffering)

        controller.clearError()
        assertNull(controller.playbackState.value.playbackError)
    }

    @Test
    fun `MediaItem IPC stripping of localConfiguration still reconstructs valid playable MediaItem`() {
        val vodMediaItem = TestFixtures.track1.toMediaItem()
        // Simular Binder IPC de Media3 donde localConfiguration es null al llegar a onSetMediaItems
        val strippedVod = vodMediaItem.buildUpon()
            .setUri(null as Uri?)
            .build()
        assertNull(strippedVod.localConfiguration)

        val restoredVod = strippedVod.toPlayableItemOrNull()?.toMediaItem()
        assertNotNull(restoredVod)
        assertEquals(TestFixtures.track1.streamUrl, restoredVod?.localConfiguration?.uri?.toString())
        assertEquals(TestFixtures.track1.id, restoredVod?.localConfiguration?.customCacheKey)

        val radioMediaItem = TestFixtures.radio1.toMediaItem()
        val strippedRadio = radioMediaItem.buildUpon()
            .setUri(null as Uri?)
            .build()
        assertNull(strippedRadio.localConfiguration)

        val restoredRadio = strippedRadio.toPlayableItemOrNull()?.toMediaItem()
        assertNotNull(restoredRadio)
        assertEquals(TestFixtures.radio1.streamUrl, restoredRadio?.localConfiguration?.uri?.toString())
        assertNull(restoredRadio?.localConfiguration?.customCacheKey)
    }

    private fun buildController(
        connector: ControllerConnector
    ): PlaybackController {
        return PlaybackController(
            context = context,
            audioPreferencesRepository = prefsRepo,
            usbDirectAudioManager = UsbDirectAudioManager(context),
            ebuR128AudioProcessor = EbuR128AudioProcessor(),
            sonicLogoPlayer = SonicLogoPlayer(testDispatcher),
            diaryRepository = diaryRepo,
            widgetSnapshotStore = Cut33WidgetSnapshotStore(context, testDispatcher),
            mainDispatcher = testDispatcher,
            customConnector = connector
        )
    }

    private class FakePlayerGateway : PlayerGateway {
        private val items = mutableListOf<MediaItem>()
        private val listeners = mutableListOf<Player.Listener>()

        override val isConnected: Boolean = true
        override val mediaItemCount: Int get() = items.size
        override var currentMediaItemIndex: Int = -1
        override val currentMediaItem: MediaItem? get() = items.getOrNull(currentMediaItemIndex)
        override val currentTracks: Tracks = Tracks.EMPTY
        override val deviceInfo: DeviceInfo = DeviceInfo.UNKNOWN
        override val duration: Long = C.TIME_UNSET
        override val currentPosition: Long = 0L
        override var playbackState: Int = Player.STATE_IDLE
        override var playWhenReady: Boolean = false
        override var isPlaying: Boolean = false
        override var shuffleModeEnabled: Boolean = false
        override var repeatMode: Int = Player.REPEAT_MODE_OFF

        var setMediaItemsCalls = 0
        var prepareCalls = 0
        var playCalls = 0
        var pauseCalls = 0

        override fun getMediaItemAt(index: Int): MediaItem = items[index]
        override fun hasNextMediaItem(): Boolean = currentMediaItemIndex in 0 until items.lastIndex
        override fun hasPreviousMediaItem(): Boolean = currentMediaItemIndex > 0
        override fun isCommandAvailable(command: Int): Boolean = true

        override fun setMediaItems(
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ) {
            setMediaItemsCalls++
            items.clear()
            items.addAll(mediaItems)
            currentMediaItemIndex = startIndex.coerceIn(0, (items.lastIndex).coerceAtLeast(0))
        }

        fun clearMediaItems() {
            items.clear()
            currentMediaItemIndex = -1
            playbackState = Player.STATE_IDLE
            playWhenReady = false
            isPlaying = false
        }

        override fun addMediaItem(mediaItem: MediaItem) {
            items.add(mediaItem)
        }

        override fun addMediaItem(index: Int, mediaItem: MediaItem) {
            items.add(index, mediaItem)
        }

        override fun moveMediaItem(currentIndex: Int, newIndex: Int) {
            val moved = items.removeAt(currentIndex)
            items.add(newIndex, moved)
        }

        override fun removeMediaItem(index: Int) {
            items.removeAt(index)
        }

        override fun seekTo(positionMs: Long) {}

        override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
            currentMediaItemIndex = mediaItemIndex
        }

        override fun seekToNextMediaItem() {
            if (hasNextMediaItem()) currentMediaItemIndex++
        }

        override fun seekToPreviousMediaItem() {
            if (hasPreviousMediaItem()) currentMediaItemIndex--
        }

        override fun prepare() {
            prepareCalls++
            if (items.isNotEmpty() && playbackState == Player.STATE_IDLE) {
                playbackState = Player.STATE_BUFFERING
                listeners.forEach { it.onPlaybackStateChanged(playbackState) }
            }
        }

        override fun play() {
            playCalls++
            playWhenReady = true
            listeners.forEach { it.onPlayWhenReadyChanged(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) }
        }

        override fun pause() {
            pauseCalls++
            playWhenReady = false
            isPlaying = false
            listeners.forEach { it.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) }
            listeners.forEach { it.onIsPlayingChanged(false) }
        }

        fun emitPlaying() {
            playbackState = Player.STATE_READY
            playWhenReady = true
            isPlaying = true
            listeners.forEach { it.onPlaybackStateChanged(Player.STATE_READY) }
            listeners.forEach { it.onIsPlayingChanged(true) }
        }

        override fun addListener(listener: Player.Listener) {
            listeners.add(listener)
        }

        override fun removeListener(listener: Player.Listener) {
            listeners.remove(listener)
        }
    }
}
