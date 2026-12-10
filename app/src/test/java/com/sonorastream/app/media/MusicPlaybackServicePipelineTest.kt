package com.sonorastream.app.media

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.test.core.app.ApplicationProvider
import com.sonorastream.app.FakeAudiusApiService
import com.sonorastream.app.FakeRadioBrowserApiService
import com.sonorastream.app.R
import com.sonorastream.app.TestFixtures
import com.sonorastream.app.data.local.AppDatabase
import com.sonorastream.app.data.offline.OfflineDownloadManager
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.data.repository.DiaryRepositoryImpl
import com.sonorastream.app.data.repository.MusicRepositoryImpl
import com.sonorastream.app.di.VodCacheLiveBypassDataSource
import com.sonorastream.app.domain.model.AudioPreferences
import com.sonorastream.app.media.dsp.EbuR128AudioProcessor
import com.sonorastream.app.media.dsp.SonicLogoPlayer
import com.sonorastream.app.media.usb.UsbDirectAudioManager
import com.sonorastream.app.presentation.atmosphere.AmbientBleedEngine
import com.sonorastream.app.presentation.components.SignalPathBottomSheet
import com.sonorastream.app.presentation.player.FullPlayerSheet
import com.sonorastream.app.presentation.player.MiniPlayerBar
import com.sonorastream.app.presentation.player.PlayerUiState
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.widget.Cut33WidgetSnapshotStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.IOException

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class, qualifiers = "w411dp-h915dp-xxhdpi")
class MusicPlaybackServicePipelineTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var baseContext: Context
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: AudioPreferencesRepository
    private lateinit var diaryRepo: DiaryRepositoryImpl
    private lateinit var musicRepo: MusicRepositoryImpl
    private lateinit var offlineManager: OfflineDownloadManager
    private lateinit var activeRegistry: ActiveMediaRegistry

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        baseContext = ApplicationProvider.getApplicationContext()
        context = TestFixtures.dataStoreSafeContext(baseContext)
        db = TestFixtures.inMemoryDb(context)
        prefsRepo = AudioPreferencesRepository(context)
        runBlocking { TestFixtures.resetAudioPreferences(prefsRepo) }
        diaryRepo = DiaryRepositoryImpl(
            diaryDao = db.diaryDao(),
            atrilDao = db.atrilDao(),
            audioPreferencesRepository = prefsRepo,
            ioDispatcher = testDispatcher
        )
        musicRepo = MusicRepositoryImpl(
            context = context,
            audiusApi = FakeAudiusApiService(),
            radioBrowserApi = FakeRadioBrowserApiService(),
            favoriteDao = db.favoriteDao(),
            followedArtistDao = db.followedArtistDao(),
            recentSearchDao = db.recentSearchDao(),
            ioDispatcher = testDispatcher
        )
        offlineManager = OfflineDownloadManager(
            context = context,
            okHttpClient = OkHttpClient(),
            offlineDownloadDao = db.offlineDownloadDao(),
            ioDispatcher = testDispatcher
        )
        activeRegistry = ActiveMediaRegistry()
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `service resolves binder-stripped Audius VOD and RadioBrowser LIVE items via ActiveMediaRegistry and clamps startIndex`() = runBlocking {
        activeRegistry.registerAll(listOf(TestFixtures.track1, TestFixtures.radio1))
        val service = buildTestableService()

        // Simular serialización Binder real de Media3 donde localConfiguration desaparece
        val bundledVod = MediaItem.fromBundle(
            TestFixtures.track1.toMediaItem().toBundle()
        )
        val strippedVodNoExtras = bundledVod.buildUpon()
            .setUri(null as Uri?)
            .setMediaMetadata(
                bundledVod.mediaMetadata.buildUpon()
                    .setExtras(Bundle.EMPTY)
                    .build()
            )
            .build()
        assertNull(strippedVodNoExtras.localConfiguration)

        val bundledRadio = MediaItem.fromBundle(
            TestFixtures.radio1.toMediaItem().toBundle()
        )
        val strippedRadioNoExtras = bundledRadio.buildUpon()
            .setUri(null as Uri?)
            .setMediaMetadata(
                bundledRadio.mediaMetadata.buildUpon()
                    .setExtras(Bundle.EMPTY)
                    .build()
            )
            .build()
        assertNull(strippedRadioNoExtras.localConfiguration)

        val resolvedList = service.resolvePlayableMediaItems(
            listOf(strippedVodNoExtras, strippedRadioNoExtras)
        )
        assertEquals(2, resolvedList.size)
        assertEquals(
            TestFixtures.track1.streamUrl,
            resolvedList[0].localConfiguration?.uri?.toString()
        )
        assertEquals(
            TestFixtures.track1.id,
            resolvedList[0].localConfiguration?.customCacheKey
        )
        assertEquals(
            TestFixtures.radio1.streamUrl,
            resolvedList[1].localConfiguration?.uri?.toString()
        )
        assertNull(resolvedList[1].localConfiguration?.customCacheKey)

        // Verificar clamping de onSetMediaItems para startIndex fuera de rango y C.INDEX_UNSET
        val clampedHigh = service.resolveMediaItemsWithStartPosition(
            mediaItems = listOf(strippedVodNoExtras, strippedRadioNoExtras),
            startIndex = 99,
            startPositionMs = 1_250L
        )
        assertEquals(2, clampedHigh.mediaItems.size)
        assertEquals(1, clampedHigh.startIndex)
        assertEquals(1_250L, clampedHigh.startPositionMs)

        val clampedUnset = service.resolveMediaItemsWithStartPosition(
            mediaItems = listOf(strippedVodNoExtras, strippedRadioNoExtras),
            startIndex = C.INDEX_UNSET,
            startPositionMs = 0L
        )
        assertEquals(0, clampedUnset.startIndex)

        // Un MediaItem huérfano sin URI, extras, Registry ni Room debe fallar explícitamente
        val orphanItem = MediaItem.Builder().setMediaId("unknown_orphan_id").build()
        var thrownError: Throwable? = null
        try {
            service.resolveMediaItemsWithStartPosition(
                mediaItems = listOf(orphanItem),
                startIndex = 0,
                startPositionMs = 0L
            )
        } catch (t: Throwable) {
            thrownError = t
        }
        assertTrue(thrownError is IllegalArgumentException)
    }

    @Test
    fun `service resolves un-registered items via requestMetadata uri and Room fallback`() = runBlocking {
        musicRepo.toggleFavorite(TestFixtures.track2)
        val service = buildTestableService()

        // Sin ActiveMediaRegistry: track2 debe resolverse desde FavoriteDao en Room
        val bareDbItem = MediaItem.Builder().setMediaId(TestFixtures.track2.id).build()
        val resolvedFromRoom = service.resolvePlayableMediaItem(bareDbItem)
        assertNotNull(resolvedFromRoom)
        assertEquals(
            TestFixtures.track2.streamUrl,
            resolvedFromRoom?.localConfiguration?.uri?.toString()
        )

        // Sin ActiveMediaRegistry ni Room, pero con requestMetadata.mediaUri (típico de MediaController IPC)
        val requestMetadataOnly = TestFixtures.radio2.toMediaItem().buildUpon()
            .setUri(null as Uri?)
            .setMediaMetadata(
                TestFixtures.radio2.toMediaItem().mediaMetadata.buildUpon()
                    .setExtras(Bundle.EMPTY)
                    .build()
            )
            .build()
        assertNull(requestMetadataOnly.localConfiguration)
        assertEquals(
            TestFixtures.radio2.streamUrl,
            requestMetadataOnly.requestMetadata.mediaUri?.toString()
        )

        val resolvedFromRequestMetadata = service.resolvePlayableMediaItem(requestMetadataOnly)
        assertNotNull(resolvedFromRequestMetadata)
        assertEquals(
            TestFixtures.radio2.streamUrl,
            resolvedFromRequestMetadata?.localConfiguration?.uri?.toString()
        )
    }

    @Test
    fun `VodCacheLiveBypassDataSource falls back to live HTTP when SimpleCache throws on VOD open`() {
        val throwingCacheSource = object : androidx.media3.datasource.BaseDataSource(/* isNetwork = */ false) {
            override fun open(dataSpec: DataSpec): Long {
                throw androidx.media3.datasource.cache.Cache.CacheException("Simulated cache lock")
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT
            override fun getUri(): Uri? = null
            override fun close() {}
        }
        val payload = "ID3\u0004TESTAUDIO".toByteArray()
        var fallbackOpened = false
        var cursor = 0
        val liveFallbackSource = object : androidx.media3.datasource.BaseDataSource(/* isNetwork = */ true) {
            private var openedUri: Uri? = null
            override fun open(dataSpec: DataSpec): Long {
                fallbackOpened = true
                openedUri = dataSpec.uri
                cursor = 0
                return payload.size.toLong()
            }

            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (cursor >= payload.size) return C.RESULT_END_OF_INPUT
                val toCopy = minOf(length, payload.size - cursor)
                System.arraycopy(payload, cursor, buffer, offset, toCopy)
                cursor += toCopy
                return toCopy
            }

            override fun getUri(): Uri? = openedUri
            override fun close() {
                openedUri = null
            }
        }
        val unusedFile = object : androidx.media3.datasource.BaseDataSource(false) {
            override fun open(dataSpec: DataSpec): Long = throw IOException("Not used")
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int = C.RESULT_END_OF_INPUT
            override fun getUri(): Uri? = null
            override fun close() {}
        }

        val routed = VodCacheLiveBypassDataSource(
            cacheDataSource = throwingCacheSource,
            liveHttpDataSource = liveFallbackSource,
            fileDataSource = unusedFile,
            platformDataSource = unusedFile,
            offlineDownloadManager = offlineManager
        )

        val dataSpec = DataSpec.Builder()
            .setUri(Uri.parse(TestFixtures.track1.streamUrl))
            .setKey(TestFixtures.track1.id)
            .build()
        val length = routed.open(dataSpec)
        assertTrue(fallbackOpened)
        assertEquals(payload.size.toLong(), length)
        val out = ByteArray(payload.size)
        assertEquals(payload.size, routed.read(out, 0, out.size))
        assertEquals(String(payload), String(out))
        routed.close()
    }

    @kotlin.OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun `IDLE to BUFFERING to READY transitions flip MiniPlayer FullPlayer Play to Pause and populate SignalPath diagnostics`() {
        val gate = CompletableDeferred<PlayerGateway?>()
        val gateway = PipelineFakeGateway()
        val controller = buildController { gate.await() }
        val bleedEngine = AmbientBleedEngine(context, Dispatchers.Default)

        var showFullPlayer by mutableStateOf(false)
        var showSignalSheet by mutableStateOf(false)

        composeRule.setContent {
            val playback by controller.playbackState.collectAsStateWithLifecycle()
            val uiState = PlayerUiState(
                playback = playback,
                audioPreferences = AudioPreferences()
            )
            Cut33Theme(darkTheme = true) {
                Column(modifier = Modifier.fillMaxSize()) {
                    MiniPlayerBar(
                        uiState = uiState,
                        playbackProgressFlow = controller.playbackProgress,
                        onExpandPlayer = { showFullPlayer = true },
                        onTogglePlayPause = { controller.togglePlayPause() },
                        onToggleFavorite = {}
                    )
                    if (showFullPlayer) {
                        FullPlayerSheet(
                            uiState = uiState,
                            playbackProgressFlow = controller.playbackProgress,
                            appDarkTheme = true,
                            ambientBleedEngine = bleedEngine,
                            onDismiss = { showFullPlayer = false },
                            onTogglePlayPause = { controller.togglePlayPause() },
                            onSeekTo = {},
                            onSeekBy = {},
                            onSkipToNext = {},
                            onSkipToPrevious = {},
                            onToggleShuffle = {},
                            onCycleRepeatMode = {},
                            onToggleFavorite = {},
                            onOpenSignalPath = { showSignalSheet = true },
                            onOpenMoreActions = {},
                            onJumpToQueueIndex = {},
                            onMoveQueueItem = { _, _ -> },
                            onRemoveQueueItem = {},
                            widthSizeClass = WindowWidthSizeClass.Compact
                        )
                    }
                    if (showSignalSheet) {
                        SignalPathBottomSheet(
                            signalPath = playback.signalPath,
                            preferences = uiState.audioPreferences,
                            onDismiss = { showSignalSheet = false },
                            onSelectEbuR128Mode = {},
                            onToggleUsbDirectMode = {},
                            onToggleSeekprint = {},
                            engineDiagnostics = playback.engineDiagnostics
                        )
                    }
                }
            }
        }

        // Pausar autoAdvance mientras isBuffering == true (rememberInfiniteTransition en MiniProgressStrip)
        composeRule.mainClock.autoAdvance = false
        controller.playQueue(listOf(TestFixtures.track1, TestFixtures.radio1), startIndex = 0)
        assertNotNull(activeRegistry.get(TestFixtures.track1.id))
        assertNotNull(activeRegistry.get(TestFixtures.radio1.id))

        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.mainClock.advanceTimeBy(50L)

        // MiniPlayer ya debe mostrar el botón en estado Pause (buffering optimista activo)
        val pauseDesc = context.getString(R.string.action_pause)
        composeRule.onNodeWithContentDescription(pauseDesc).assertIsDisplayed()

        // 2. Completar conexión y avanzar IDLE -> BUFFERING -> READY
        gate.complete(gateway)
        assertEquals(2, gateway.mediaItemCount)
        assertEquals(1, gateway.prepareCalls)
        assertEquals(1, gateway.playCalls)
        assertEquals(ControllerConnectionStatus.CONNECTED, controller.playbackState.value.engineDiagnostics.controllerStatus)
        assertEquals("PLAY/PREP/SET OK", controller.playbackState.value.engineDiagnostics.commandsSummary)

        gateway.emitBuffering()
        assertTrue(controller.playbackState.value.isBuffering)
        assertEquals(Player.STATE_BUFFERING, controller.playbackState.value.engineDiagnostics.exoPlaybackState)

        gateway.emitReadyPlaying()
        composeRule.mainClock.autoAdvance = true
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()

        val readyState = controller.playbackState.value
        assertTrue(readyState.isPlaying)
        assertFalse(readyState.isBuffering)
        assertEquals(Player.STATE_READY, readyState.engineDiagnostics.exoPlaybackState)
        assertTrue(readyState.engineDiagnostics.playWhenReady)
        assertTrue(readyState.engineDiagnostics.isPlaying)
        assertEquals(2, readyState.engineDiagnostics.exoMediaItemCount)
        assertEquals("api.audius.co", readyState.engineDiagnostics.resolvedStreamHost)

        // 3. Abrir FullPlayerSheet y comprobar botón Pause
        showFullPlayer = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("full_player_play_pause_button").assertIsDisplayed()
        assertEquals(2, composeRule.onAllNodes(androidx.compose.ui.test.hasContentDescription(pauseDesc)).fetchSemanticsNodes().size)

        // 4. Abrir SignalPathBottomSheet y verificar bloque real Engine Diagnostics
        showSignalSheet = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("signal_engine_diagnostics").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("CONNECTED").assertIsDisplayed()
        composeRule.onNodeWithText("PLAY/PREP/SET OK").assertIsDisplayed()
        composeRule.onNodeWithText("READY (items = 2)").assertIsDisplayed()
        composeRule.onNodeWithText("api.audius.co").assertIsDisplayed()

        gateway.pause()
    }

    @Test
    fun `onConnect grants COMMAND_PLAY_PAUSE COMMAND_PREPARE COMMAND_CHANGE_MEDIA_ITEMS and COMMAND_SET_MEDIA_ITEM`() {
        val service = buildTestableService()
        val exoPlayer = ExoPlayer.Builder(baseContext).build()
        val session = MediaSession.Builder(baseContext, exoPlayer)
            .setId("cut33_on_connect_test_${System.nanoTime()}")
            .build()
        try {
            val sameAppController = MediaSession.ControllerInfo.createTestOnlyControllerInfo(
                baseContext.packageName,
                10001,
                10001,
                1,
                MediaSession.ControllerInfo.LEGACY_CONTROLLER_INTERFACE_VERSION,
                false,
                Bundle.EMPTY,
                true
            )
            val externalController = MediaSession.ControllerInfo.createTestOnlyControllerInfo(
                "com.sonorastream.external.test",
                10002,
                10002,
                1,
                MediaSession.ControllerInfo.LEGACY_CONTROLLER_INTERFACE_VERSION,
                false,
                Bundle.EMPTY,
                false
            )

            listOf(sameAppController, externalController).forEach { controllerInfo ->
                val result = service.librarySessionCallback.onConnect(session, controllerInfo)
                assertTrue(result.isAccepted)
                val cmds = result.availablePlayerCommands
                assertTrue(cmds.contains(Player.COMMAND_PLAY_PAUSE))
                assertTrue(cmds.contains(Player.COMMAND_PREPARE))
                assertTrue(cmds.contains(Player.COMMAND_CHANGE_MEDIA_ITEMS))
                assertTrue(cmds.contains(Player.COMMAND_SET_MEDIA_ITEM))
                assertTrue(cmds.contains(Player.COMMAND_STOP))
                assertTrue(cmds.contains(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM))
                assertTrue(cmds.contains(Player.COMMAND_SEEK_TO_PREVIOUS))
                assertTrue(cmds.contains(Player.COMMAND_SEEK_TO_NEXT))
                assertTrue(cmds.contains(Player.COMMAND_SET_REPEAT_MODE))
                assertTrue(cmds.contains(Player.COMMAND_SET_SHUFFLE_MODE))
                assertTrue(cmds.contains(Player.COMMAND_GET_CURRENT_MEDIA_ITEM))
                assertTrue(cmds.contains(Player.COMMAND_GET_TIMELINE))
                assertTrue(cmds.contains(Player.COMMAND_GET_METADATA))
                assertTrue(cmds.contains(Player.COMMAND_GET_TRACKS))
            }
        } finally {
            session.release()
            exoPlayer.release()
        }
    }

    private fun buildTestableService(): MusicPlaybackService {
        return MusicPlaybackService().apply {
            activeMediaRegistry = this@MusicPlaybackServicePipelineTest.activeRegistry
            favoriteDao = db.favoriteDao()
            atrilDao = db.atrilDao()
            diaryDao = db.diaryDao()
            playlistDao = db.playlistDao()
            offlineDownloadDao = db.offlineDownloadDao()
            musicRepository = this@MusicPlaybackServicePipelineTest.musicRepo
            ioDispatcher = testDispatcher
        }
    }

    private fun buildController(connector: ControllerConnector): PlaybackController {
        return PlaybackController(
            context = context,
            audioPreferencesRepository = prefsRepo,
            usbDirectAudioManager = UsbDirectAudioManager(context),
            ebuR128AudioProcessor = EbuR128AudioProcessor(),
            sonicLogoPlayer = SonicLogoPlayer(testDispatcher),
            diaryRepository = diaryRepo,
            widgetSnapshotStore = Cut33WidgetSnapshotStore(context, testDispatcher),
            activeMediaRegistry = activeRegistry,
            mainDispatcher = testDispatcher,
            customConnector = connector
        )
    }

    private class PipelineFakeGateway : PlayerGateway {
        private val items = mutableListOf<MediaItem>()
        private val listeners = mutableListOf<Player.Listener>()

        override val isConnected: Boolean = true
        override val mediaItemCount: Int get() = items.size
        override var currentMediaItemIndex: Int = -1
        override val currentMediaItem: MediaItem? get() = items.getOrNull(currentMediaItemIndex)
        override val currentTracks: Tracks = Tracks.EMPTY
        override val deviceInfo: DeviceInfo = DeviceInfo.UNKNOWN
        override val duration: Long = 240_000L
        override val currentPosition: Long = 0L
        override var playbackState: Int = Player.STATE_IDLE
        override var playWhenReady: Boolean = false
        override var isPlaying: Boolean = false
        override var shuffleModeEnabled: Boolean = false
        override var repeatMode: Int = Player.REPEAT_MODE_OFF

        var prepareCalls = 0
        var playCalls = 0

        override fun getMediaItemAt(index: Int): MediaItem = items[index]
        override fun hasNextMediaItem(): Boolean = currentMediaItemIndex in 0 until items.lastIndex
        override fun hasPreviousMediaItem(): Boolean = currentMediaItemIndex > 0
        override fun isCommandAvailable(command: Int): Boolean = true

        override fun setMediaItems(
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ) {
            items.clear()
            items.addAll(mediaItems)
            currentMediaItemIndex = startIndex.coerceIn(0, items.lastIndex.coerceAtLeast(0))
            // Permanecer inicialmente en STATE_IDLE como hace MediaControllerImplBase antes del handshake IPC
            playbackState = Player.STATE_IDLE
            listeners.forEach { it.onTimelineChanged(androidx.media3.common.Timeline.EMPTY, Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED) }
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
        }

        override fun play() {
            playCalls++
            playWhenReady = true
            listeners.forEach { it.onPlayWhenReadyChanged(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) }
        }

        override fun pause() {
            playWhenReady = false
            isPlaying = false
            listeners.forEach { it.onPlayWhenReadyChanged(false, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST) }
            listeners.forEach { it.onIsPlayingChanged(false) }
        }

        fun emitBuffering() {
            playbackState = Player.STATE_BUFFERING
            playWhenReady = true
            isPlaying = false
            listeners.forEach { it.onPlaybackStateChanged(Player.STATE_BUFFERING) }
        }

        fun emitReadyPlaying() {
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
