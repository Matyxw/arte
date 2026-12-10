package com.sonorastream.app.media

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.annotation.VisibleForTesting
import androidx.media3.common.C
import androidx.media3.common.DeviceInfo
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.mediarouter.media.MediaRouter
import com.sonorastream.app.R
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.domain.model.AudioPreferences
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.domain.repository.DiaryRepository
import com.sonorastream.app.media.dsp.EbuR128AudioProcessor
import com.sonorastream.app.media.dsp.SonicLogoPlayer
import com.sonorastream.app.media.usb.UsbAudioStatus
import com.sonorastream.app.media.usb.UsbDirectAudioManager
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext
import com.sonorastream.app.widget.Cut33WidgetSnapshotStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.TimeoutException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Puente mínimo testeable sobre AndroidX Media3 MediaController.
 * En producción envuelve directamente al MediaController real sin sobrecarga;
 * en tests unitarios permite simular conexión asíncrona, buffering y errores.
 */
internal interface PlayerGateway {
    val isConnected: Boolean
    val mediaItemCount: Int
    val currentMediaItemIndex: Int
    val currentMediaItem: MediaItem?
    val currentTracks: Tracks
    val deviceInfo: DeviceInfo
    val duration: Long
    val currentPosition: Long
    val playbackState: Int
    val playWhenReady: Boolean
    val isPlaying: Boolean
    var shuffleModeEnabled: Boolean
    var repeatMode: Int

    fun getMediaItemAt(index: Int): MediaItem
    fun hasNextMediaItem(): Boolean
    fun hasPreviousMediaItem(): Boolean
    fun isCommandAvailable(command: Int): Boolean
    fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long)
    fun addMediaItem(mediaItem: MediaItem)
    fun addMediaItem(index: Int, mediaItem: MediaItem)
    fun moveMediaItem(currentIndex: Int, newIndex: Int)
    fun removeMediaItem(index: Int)
    fun seekTo(positionMs: Long)
    fun seekTo(mediaItemIndex: Int, positionMs: Long)
    fun seekToNextMediaItem()
    fun seekToPreviousMediaItem()
    fun prepare()
    fun play()
    fun pause()
    fun addListener(listener: Player.Listener)
    fun removeListener(listener: Player.Listener)
}

internal fun interface ControllerConnector {
    suspend fun connect(): PlayerGateway?
}

private class MediaControllerGateway(
    private val controller: MediaController
) : PlayerGateway {
    override val isConnected: Boolean get() = controller.isConnected
    override val mediaItemCount: Int get() = controller.mediaItemCount
    override val currentMediaItemIndex: Int get() = controller.currentMediaItemIndex
    override val currentMediaItem: MediaItem? get() = controller.currentMediaItem
    override val currentTracks: Tracks get() = controller.currentTracks
    override val deviceInfo: DeviceInfo get() = controller.deviceInfo
    override val duration: Long get() = controller.duration
    override val currentPosition: Long get() = controller.currentPosition
    override val playbackState: Int get() = controller.playbackState
    override val playWhenReady: Boolean get() = controller.playWhenReady
    override val isPlaying: Boolean get() = controller.isPlaying

    override var shuffleModeEnabled: Boolean
        get() = controller.shuffleModeEnabled
        set(value) {
            controller.shuffleModeEnabled = value
        }

    override var repeatMode: Int
        get() = controller.repeatMode
        set(value) {
            controller.repeatMode = value
        }

    override fun getMediaItemAt(index: Int): MediaItem = controller.getMediaItemAt(index)
    override fun hasNextMediaItem(): Boolean = controller.hasNextMediaItem()
    override fun hasPreviousMediaItem(): Boolean = controller.hasPreviousMediaItem()
    override fun isCommandAvailable(command: Int): Boolean = controller.isCommandAvailable(command)
    override fun setMediaItems(mediaItems: List<MediaItem>, startIndex: Int, startPositionMs: Long) {
        controller.setMediaItems(mediaItems, startIndex, startPositionMs)
    }
    override fun addMediaItem(mediaItem: MediaItem) = controller.addMediaItem(mediaItem)
    override fun addMediaItem(index: Int, mediaItem: MediaItem) = controller.addMediaItem(index, mediaItem)
    override fun moveMediaItem(currentIndex: Int, newIndex: Int) = controller.moveMediaItem(currentIndex, newIndex)
    override fun removeMediaItem(index: Int) = controller.removeMediaItem(index)
    override fun seekTo(positionMs: Long) = controller.seekTo(positionMs)
    override fun seekTo(mediaItemIndex: Int, positionMs: Long) = controller.seekTo(mediaItemIndex, positionMs)
    override fun seekToNextMediaItem() = controller.seekToNextMediaItem()
    override fun seekToPreviousMediaItem() = controller.seekToPreviousMediaItem()
    override fun prepare() = controller.prepare()
    override fun play() = controller.play()
    override fun pause() = controller.pause()
    override fun addListener(listener: Player.Listener) = controller.addListener(listener)
    override fun removeListener(listener: Player.Listener) = controller.removeListener(listener)
}

/**
 * Fachada reactiva entre AndroidX Media3 MediaController, la cadena DSP/USB
 * y los ViewModels de Jetpack Compose.
 * Desacopla playbackProgress (tick de 250 ms) de playbackState para evitar recomposiciones globales.
 */
@Singleton
class PlaybackController internal constructor(
    private val context: Context,
    private val audioPreferencesRepository: AudioPreferencesRepository,
    private val usbDirectAudioManager: UsbDirectAudioManager,
    @OptIn(UnstableApi::class) private val ebuR128AudioProcessor: EbuR128AudioProcessor,
    private val sonicLogoPlayer: SonicLogoPlayer,
    private val diaryRepository: DiaryRepository,
    private val widgetSnapshotStore: Cut33WidgetSnapshotStore,
    private val mainDispatcher: CoroutineDispatcher,
    private val customConnector: ControllerConnector?,
    private val activeMediaRegistry: ActiveMediaRegistry = ActiveMediaRegistry()
) {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        audioPreferencesRepository: AudioPreferencesRepository,
        usbDirectAudioManager: UsbDirectAudioManager,
        @OptIn(UnstableApi::class) ebuR128AudioProcessor: EbuR128AudioProcessor,
        sonicLogoPlayer: SonicLogoPlayer,
        diaryRepository: DiaryRepository,
        widgetSnapshotStore: Cut33WidgetSnapshotStore,
        activeMediaRegistry: ActiveMediaRegistry
    ) : this(
        context = context,
        audioPreferencesRepository = audioPreferencesRepository,
        usbDirectAudioManager = usbDirectAudioManager,
        ebuR128AudioProcessor = ebuR128AudioProcessor,
        sonicLogoPlayer = sonicLogoPlayer,
        diaryRepository = diaryRepository,
        widgetSnapshotStore = widgetSnapshotStore,
        mainDispatcher = Dispatchers.Main.immediate,
        customConnector = null,
        activeMediaRegistry = activeMediaRegistry
    )

    private val controllerScope = CoroutineScope(SupervisorJob() + mainDispatcher)
    private val connectionMutex = Mutex()

    private var playerGateway: PlayerGateway? = null
    private var progressPollingJob: Job? = null
    private var idleStartWatchdogJob: Job? = null
    private var awaitingPlayStartUntilMs: Long = 0L

    @Volatile
    private var pendingPlayAction: ((PlayerGateway) -> Unit)? = null

    private var latestPreferences = AudioPreferences()
    private var latestUsbStatus = UsbAudioStatus()
    private var lastObservedCodecLabel = "—"
    private var lastObservedMimeType: String? = null
    private var lastObservedSampleRateHz = 0
    private var lastObservedBitrateBps = 0
    private var lastObservedChannelCount = 0
    private var isRemoteCastActive = false
    private var activeCastDeviceName: String? = null
    private var controllerStatus = ControllerConnectionStatus.CONNECTING
    private var controllerFailureReason: String? = null
    private var resolvedStreamHost: String = "NONE"
    private var lastErrorDetail: String = "—"

    // Estado de telemetría Capa 1 / Capa 2 (sin duplicar por pausas ni reanudaciones)
    private var activeSessionKey: String? = null
    private var activeSessionItem: PlayableItem? = null
    private var activeListenedMs: Long = 0L
    private var lastTelemetryTickWallMs: Long = 0L
    private var lastTelemetryFlushWallMs: Long = 0L

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _playbackProgress = MutableStateFlow(PlaybackProgress())
    val playbackProgress: StateFlow<PlaybackProgress> = _playbackProgress.asStateFlow()

    private val playerListener = object : Player.Listener {

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val prevItem = activeSessionItem
            val prevProgress = _playbackProgress.value
            val prevCompleted = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                (prevItem?.type == StreamType.ON_DEMAND_TRACK &&
                    prevProgress.durationMs > 0L &&
                    prevProgress.positionMs >= (prevProgress.durationMs * 0.85).toLong())
            flushActiveSessionTelemetry(isTrackCompleted = prevCompleted)

            syncStateFromPlayer(clearError = true)
            resetSessionTelemetryFor(_playbackState.value.currentItem, playerGateway?.isPlaying == true)
            updateProgressPolling()
            syncDspAndUsbRoute()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            syncStateFromPlayer()
        }

        override fun onTracksChanged(tracks: Tracks) {
            extractActiveAudioFormat(tracks)
            syncStateFromPlayer()
            syncDspAndUsbRoute()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            syncStateFromPlayer()
            updateProgressPolling()
            syncDspAndUsbRoute()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val now = System.currentTimeMillis()
            if (isPlaying) {
                awaitingPlayStartUntilMs = 0L
                cancelIdleStartWatchdog()
                if (activeSessionKey == null) {
                    val domain = playerGateway?.currentMediaItem?.toPlayableItemOrNull()
                        ?: _playbackState.value.currentItem
                    resetSessionTelemetryFor(domain, isPlayingNow = true)
                } else {
                    lastTelemetryTickWallMs = now
                }
            } else {
                accumulateListenDelta(now)
                lastTelemetryTickWallMs = 0L
                flushActiveSessionTelemetry(isTrackCompleted = false)
            }
            syncStateFromPlayer()
            updateProgressPolling()
            syncDspAndUsbRoute()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState != Player.STATE_IDLE) {
                awaitingPlayStartUntilMs = 0L
                cancelIdleStartWatchdog()
            }
            if (playbackState == Player.STATE_ENDED) {
                accumulateListenDelta(System.currentTimeMillis())
                lastTelemetryTickWallMs = 0L
                flushActiveSessionTelemetry(isTrackCompleted = true)
            }
            syncStateFromPlayer()
            updateProgressPolling()
            syncDspAndUsbRoute()
        }

        override fun onDeviceInfoChanged(deviceInfo: DeviceInfo) {
            updateCastRouteFromDeviceInfo(deviceInfo)
            syncStateFromPlayer()
            syncDspAndUsbRoute()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncStateFromPlayer()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncStateFromPlayer()
        }

        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
            syncStateFromPlayer()
        }

        override fun onPlayerError(error: PlaybackException) {
            awaitingPlayStartUntilMs = 0L
            cancelIdleStartWatchdog()
            accumulateListenDelta(System.currentTimeMillis())
            lastTelemetryTickWallMs = 0L
            flushActiveSessionTelemetry(isTrackCompleted = false)
            val currentItem = _playbackState.value.currentItem
            lastErrorDetail = formatErrorDetail(error)
            Log.e(
                AUDIO_LOG_TAG,
                "Playback error code=${error.errorCodeName} itemId=${currentItem?.id} url=${currentItem?.streamUrl} detail=$lastErrorDetail",
                error
            )
            val friendlyMessage = mapPlaybackError(error, currentItem)
            _playbackState.update { current ->
                val updated = current.copy(
                    isPlaying = false,
                    playWhenReady = false,
                    isBuffering = false,
                    errorMessage = friendlyMessage
                )
                updated.copy(engineDiagnostics = buildEngineDiagnostics(playerGateway))
            }
            widgetSnapshotStore.publishPlaybackState(currentItem, false)
            usbDirectAudioManager.releasePreferredAttributes()
            stopProgressPolling()
        }
    }

    init {
        controllerScope.launch {
            if (customConnector == null) {
                delay(STARTUP_CONTROLLER_DEFER_MS)
            }
            ensureController(showErrorOnFailure = false)
        }
        controllerScope.launch {
            combine(
                audioPreferencesRepository.preferences,
                usbDirectAudioManager.status
            ) { prefs, usb -> prefs to usb }.collect { (prefs, usb) ->
                latestPreferences = prefs
                latestUsbStatus = usb
                syncDspAndUsbRoute()
                _playbackState.update { current ->
                    current.copy(signalPath = buildSignalPathInfo(current))
                }
            }
        }
    }

    /**
     * Solicita reproducir una lista/álbum protegiendo colas manuales activas (v7.0 §5.2).
     */
    fun playQueue(
        items: List<PlayableItem>,
        startIndex: Int = 0,
        respectManualQueue: Boolean = true
    ) {
        if (items.isEmpty()) return
        activeMediaRegistry.registerAll(items)
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)

        val current = _playbackState.value
        val upcomingCount = current.upcomingItems.size
        if (respectManualQueue && current.hasManualQueue && upcomingCount > 0 && current.currentItem != null) {
            _playbackState.update { state ->
                state.copy(
                    pendingQueueConfirmation = PendingQueueRequest(
                        items = items,
                        startIndex = safeIndex,
                        activeUpcomingCount = upcomingCount
                    )
                )
            }
            return
        }

        executePlayQueue(items = items, startIndex = safeIndex, markManualQueue = false)
    }

    fun confirmPendingReplaceQueue() {
        val pending = _playbackState.value.pendingQueueConfirmation ?: return
        _playbackState.update { it.copy(pendingQueueConfirmation = null) }
        executePlayQueue(items = pending.items, startIndex = pending.startIndex, markManualQueue = false)
    }

    fun confirmPendingPlayNext() {
        val pending = _playbackState.value.pendingQueueConfirmation ?: return
        val targetItem = pending.items.getOrNull(pending.startIndex)
        _playbackState.update { it.copy(pendingQueueConfirmation = null) }
        if (targetItem != null) {
            playNext(targetItem)
        }
    }

    fun dismissPendingQueueConfirmation() {
        _playbackState.update { it.copy(pendingQueueConfirmation = null) }
    }

    fun playItemNow(item: PlayableItem) {
        activeMediaRegistry.register(item)
        executePlayQueue(items = listOf(item), startIndex = 0, markManualQueue = false)
    }

    fun playNext(item: PlayableItem) {
        activeMediaRegistry.register(item)
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0) {
                executePlayQueue(items = listOf(item), startIndex = 0, markManualQueue = true)
                return@launch
            }
            val insertIndex = (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
            controller.addMediaItem(insertIndex, item.toMediaItem())
            _playbackState.update { it.copy(hasManualQueue = true) }
            syncStateFromPlayer()
        }
    }

    fun addToQueue(item: PlayableItem) {
        activeMediaRegistry.register(item)
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0) {
                executePlayQueue(items = listOf(item), startIndex = 0, markManualQueue = true)
                return@launch
            }
            controller.addMediaItem(item.toMediaItem())
            _playbackState.update { it.copy(hasManualQueue = true) }
            syncStateFromPlayer()
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            if (fromIndex !in 0 until controller.mediaItemCount) return@launch
            if (toIndex !in 0 until controller.mediaItemCount || fromIndex == toIndex) return@launch
            controller.moveMediaItem(fromIndex, toIndex)
            _playbackState.update { it.copy(hasManualQueue = true) }
            syncStateFromPlayer()
        }
    }

    fun removeQueueItem(index: Int) {
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            if (index !in 0 until controller.mediaItemCount) return@launch
            controller.removeMediaItem(index)
            syncStateFromPlayer()
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val action: (PlayerGateway) -> Unit = { controller ->
            if (index in 0 until controller.mediaItemCount) {
                _playbackState.update { it.copy(errorMessage = null, playWhenReady = true, isBuffering = true) }
                controller.seekTo(index, 0L)
                controller.prepare()
                controller.play()
            }
        }
        pendingPlayAction = action
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            flushPendingPlayAction(controller)
        }
    }

    fun toggleShuffle() {
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
            syncStateFromPlayer()
        }
    }

    fun cycleRepeatMode() {
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            controller.repeatMode = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
            syncStateFromPlayer()
        }
    }

    fun togglePlayPause() {
        val existingController = playerGateway?.takeIf { it.isConnected }
        if (existingController != null && existingController.mediaItemCount > 0) {
            performToggleOnConnectedController(existingController)
            return
        }

        val currentState = _playbackState.value
        val fallbackQueue = currentState.queueItems.ifEmpty {
            listOfNotNull(currentState.currentItem)
        }
        val fallbackIndex = currentState.currentQueueIndex
            .takeIf { it in fallbackQueue.indices }
            ?: 0

        if (fallbackQueue.isNotEmpty()) {
            activeMediaRegistry.registerAll(fallbackQueue)
        }

        if (existingController == null && fallbackQueue.isNotEmpty()) {
            // Reencolar la reproducción pendiente si MediaController aún está conectando o reconectando.
            executePlayQueue(
                items = fallbackQueue,
                startIndex = fallbackIndex,
                markManualQueue = currentState.hasManualQueue
            )
            return
        }

        pendingPlayAction = { controller ->
            if (controller.mediaItemCount == 0 && fallbackQueue.isNotEmpty()) {
                dispatchQueueToController(
                    controller = controller,
                    items = fallbackQueue,
                    startIndex = fallbackIndex
                )
            } else if (controller.mediaItemCount > 0) {
                performToggleOnConnectedController(controller)
            } else {
                Log.e(AUDIO_LOG_TAG, "togglePlayPause ignored: no items loaded in player or state")
            }
        }

        controllerScope.launch {
            val controller = ensureController(showErrorOnFailure = true) ?: return@launch
            flushPendingPlayAction(controller)
        }
    }

    private fun performToggleOnConnectedController(controller: PlayerGateway) {
        if (!controller.isCommandAvailable(Player.COMMAND_PLAY_PAUSE)) {
            reportCommandUnavailable("COMMAND_PLAY_PAUSE")
            return
        }
        val activeOrStarting = controller.isPlaying ||
            (controller.playWhenReady && controller.playbackState == Player.STATE_BUFFERING)
        if (activeOrStarting) {
            awaitingPlayStartUntilMs = 0L
            cancelIdleStartWatchdog()
            controller.pause()
            _playbackState.update { it.copy(playWhenReady = false, isPlaying = false, isBuffering = false) }
        } else {
            awaitingPlayStartUntilMs = SystemClock.elapsedRealtime() + OPTIMISTIC_START_WINDOW_MS
            lastErrorDetail = "—"
            _playbackState.update {
                it.copy(
                    errorMessage = null,
                    playWhenReady = true,
                    isBuffering = controller.playbackState != Player.STATE_READY
                )
            }
            if (controller.playbackState == Player.STATE_IDLE) {
                controller.prepare()
            } else if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0L)
            }
            controller.play()
            scheduleIdleStartWatchdog()
        }
        syncStateFromPlayer(clearError = !activeOrStarting)
    }

    fun seekTo(positionMs: Long) {
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            val currentItem = _playbackState.value.currentItem ?: return@launch
            if (currentItem.type == StreamType.LIVE_RADIO) return@launch

            val safeDuration = resolveDurationMs(controller, currentItem)
            val clampedPosition = if (safeDuration > 0L) {
                positionMs.coerceIn(0L, safeDuration)
            } else {
                positionMs.coerceAtLeast(0L)
            }

            controller.seekTo(clampedPosition)
            _playbackProgress.update { current ->
                current.copy(
                    positionMs = clampedPosition,
                    durationMs = safeDuration,
                    isLive = false
                )
            }
        }
    }

    fun seekBy(deltaMs: Long) {
        val current = _playbackState.value
        if (current.isLiveStream) return
        val progress = _playbackProgress.value
        val target = (progress.positionMs + deltaMs).coerceIn(0L, progress.durationMs.coerceAtLeast(0L))
        seekTo(target)
    }

    fun skipToNext() {
        val action: (PlayerGateway) -> Unit = { controller ->
            if (controller.hasNextMediaItem()) {
                _playbackState.update { it.copy(errorMessage = null, playWhenReady = true, isBuffering = true) }
                controller.seekToNextMediaItem()
                controller.prepare()
                controller.play()
            }
        }
        pendingPlayAction = action
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            flushPendingPlayAction(controller)
        }
    }

    fun skipToPrevious() {
        val action: (PlayerGateway) -> Unit = { controller ->
            val currentItem = _playbackState.value.currentItem
            if (currentItem?.type == StreamType.ON_DEMAND_TRACK &&
                controller.currentPosition > RESTART_TRACK_THRESHOLD_MS
            ) {
                controller.seekTo(0L)
                _playbackProgress.update { it.copy(positionMs = 0L) }
            } else if (controller.hasPreviousMediaItem()) {
                _playbackState.update { it.copy(errorMessage = null, playWhenReady = true, isBuffering = true) }
                controller.seekToPreviousMediaItem()
                controller.prepare()
                controller.play()
            }
        }
        pendingPlayAction = action
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            flushPendingPlayAction(controller)
        }
    }

    fun clearError() {
        lastErrorDetail = "—"
        _playbackState.update { current ->
            current.copy(
                errorMessage = null,
                engineDiagnostics = buildEngineDiagnostics(playerGateway)
            )
        }
    }

    private fun executePlayQueue(
        items: List<PlayableItem>,
        startIndex: Int,
        markManualQueue: Boolean
    ) {
        if (items.isEmpty()) return
        activeMediaRegistry.registerAll(items)
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        val targetItem = items[safeIndex]
        lastObservedCodecLabel = targetItem.metadata.codec ?: "—"
        lastObservedMimeType = null
        lastObservedSampleRateHz = 0
        lastObservedBitrateBps = (targetItem.metadata.bitrateKbps ?: 0) * 1000
        lastObservedChannelCount = 0
        resolvedStreamHost = extractStreamHost(targetItem)
        lastErrorDetail = "—"
        awaitingPlayStartUntilMs = SystemClock.elapsedRealtime() + OPTIMISTIC_START_WINDOW_MS

        _playbackProgress.value = PlaybackProgress(
            positionMs = 0L,
            durationMs = targetItem.durationMs ?: 0L,
            isLive = targetItem.type == StreamType.LIVE_RADIO
        )
        _playbackState.update { current ->
            val updated = current.copy(
                currentItem = targetItem,
                isPlaying = false,
                playWhenReady = true,
                isBuffering = true,
                errorMessage = null,
                queueItems = items,
                currentQueueIndex = safeIndex,
                hasManualQueue = markManualQueue
            )
            updated.copy(
                signalPath = buildSignalPathInfo(updated),
                engineDiagnostics = buildEngineDiagnostics(playerGateway)
            )
        }

        // Guardar acción pendiente para ejecutarla apenas conecte MediaController
        pendingPlayAction = { controller ->
            dispatchQueueToController(
                controller = controller,
                items = items,
                startIndex = safeIndex
            )
        }

        controllerScope.launch {
            val controller = ensureController(showErrorOnFailure = true) ?: return@launch
            flushPendingPlayAction(controller)
        }
    }

    private fun dispatchQueueToController(
        controller: PlayerGateway,
        items: List<PlayableItem>,
        startIndex: Int
    ) {
        if (items.isEmpty()) return
        activeMediaRegistry.registerAll(items)
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)

        val missingCommand = when {
            !controller.isCommandAvailable(Player.COMMAND_SET_MEDIA_ITEM) -> "COMMAND_SET_MEDIA_ITEM"
            !controller.isCommandAvailable(Player.COMMAND_PREPARE) -> "COMMAND_PREPARE"
            !controller.isCommandAvailable(Player.COMMAND_PLAY_PAUSE) -> "COMMAND_PLAY_PAUSE"
            else -> null
        }
        if (missingCommand != null) {
            reportCommandUnavailable(missingCommand)
            return
        }

        val mediaItems = items.map { it.toMediaItem() }
        val targetUri = mediaItems[safeIndex].localConfiguration?.uri
        if (targetUri == null || targetUri == Uri.EMPTY) {
            awaitingPlayStartUntilMs = 0L
            lastErrorDetail = "INVALID_STREAM_URI (${items[safeIndex].id})"
            _playbackState.update { current ->
                current.copy(
                    isPlaying = false,
                    playWhenReady = false,
                    isBuffering = false,
                    errorMessage = context.cut33LocalizedContext().getString(R.string.error_playback_unavailable),
                    engineDiagnostics = buildEngineDiagnostics(controller)
                )
            }
            return
        }

        resolvedStreamHost = extractStreamHost(items[safeIndex])
        awaitingPlayStartUntilMs = SystemClock.elapsedRealtime() + OPTIMISTIC_START_WINDOW_MS
        sonicLogoPlayer.playIfOptedIn(latestPreferences.sonicLogoEnabled)
        syncDspAndUsbRoute()
        controller.setMediaItems(mediaItems, safeIndex, C.TIME_UNSET)
        controller.prepare()
        controller.play()
        scheduleIdleStartWatchdog()
        syncStateFromPlayer(clearError = true)
    }

    private fun flushPendingPlayAction(controller: PlayerGateway) {
        val action = pendingPlayAction ?: return
        pendingPlayAction = null
        action(controller)
    }

    private suspend fun ensureController(showErrorOnFailure: Boolean = true): PlayerGateway? {
        playerGateway?.let { existing ->
            if (existing.isConnected) return existing
        }

        return connectionMutex.withLock {
            playerGateway?.let { existing ->
                if (existing.isConnected) return@withLock existing
            }

            controllerStatus = ControllerConnectionStatus.CONNECTING
            controllerFailureReason = null
            _playbackState.update { current ->
                current.copy(
                    isControllerConnected = false,
                    engineDiagnostics = buildEngineDiagnostics(playerGateway)
                )
            }

            val maxAttempts = if (showErrorOnFailure) MAX_CONNECT_ATTEMPTS else 1
            var lastError: Throwable? = null

            for (attempt in 1..maxAttempts) {
                try {
                    val controller = connectGateway()
                    if (controller != null) {
                        controller.addListener(playerListener)
                        playerGateway = controller
                        controllerStatus = ControllerConnectionStatus.CONNECTED
                        controllerFailureReason = null

                        _playbackState.update { current ->
                            current.copy(
                                isControllerConnected = true,
                                errorMessage = null,
                                engineDiagnostics = buildEngineDiagnostics(controller)
                            )
                        }
                        extractActiveAudioFormat(controller.currentTracks)
                        syncStateFromPlayer()
                        updateProgressPolling()
                        syncDspAndUsbRoute()
                        flushPendingPlayAction(controller)
                        return@withLock controller
                    }
                    lastError = IllegalStateException("MediaController returned null")
                } catch (e: Exception) {
                    lastError = e
                    Log.e(
                        AUDIO_LOG_TAG,
                        "Failed connecting MediaController (attempt $attempt/$maxAttempts)",
                        e
                    )
                }

                if (attempt < maxAttempts) {
                    delay(CONNECT_RETRY_DELAY_MS)
                }
            }

            Log.e(
                AUDIO_LOG_TAG,
                "MediaController unavailable after $maxAttempts attempt(s)",
                lastError
            )
            awaitingPlayStartUntilMs = 0L
            cancelIdleStartWatchdog()
            pendingPlayAction = null
            controllerStatus = ControllerConnectionStatus.FAILED
            val reason = lastError?.let { "${it.javaClass.simpleName}: ${it.message ?: "unavailable"}" }
                ?: "MediaController unavailable"
            controllerFailureReason = reason
            lastErrorDetail = reason
            _playbackState.update { current ->
                current.copy(
                    isControllerConnected = false,
                    isPlaying = false,
                    playWhenReady = false,
                    isBuffering = false,
                    errorMessage = if (showErrorOnFailure) {
                        context.cut33LocalizedContext().getString(R.string.error_playback_unavailable)
                    } else {
                        current.errorMessage
                    },
                    engineDiagnostics = buildEngineDiagnostics(null)
                )
            }
            null
        }
    }

    private suspend fun connectGateway(): PlayerGateway? {
        customConnector?.let { connector ->
            return connector.connect()
        }
        val sessionToken = SessionToken(
            context,
            ComponentName(context, MusicPlaybackService::class.java)
        )
        val controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        val controller = withTimeoutOrNull(CONTROLLER_CONNECT_TIMEOUT_MS) {
            controllerFuture.await()
        }
        if (controller == null) {
            MediaController.releaseFuture(controllerFuture)
            throw TimeoutException("MediaController connection timed out after ${CONTROLLER_CONNECT_TIMEOUT_MS}ms")
        }
        return MediaControllerGateway(controller)
    }

    private fun syncStateFromPlayer(clearError: Boolean = false) {
        val controller = playerGateway ?: return
        updateCastRouteFromDeviceInfo(controller.deviceInfo)
        val domainItem = controller.currentMediaItem?.toPlayableItemOrNull()
        val effectiveItem = domainItem ?: _playbackState.value.currentItem
        val isLive = effectiveItem?.type == StreamType.LIVE_RADIO

        val durationMs = if (isLive) 0L else resolveDurationMs(controller, effectiveItem)
        val positionMs = if (isLive) 0L else controller.currentPosition.coerceAtLeast(0L)

        // Evita pisar el estado optimista playWhenReady=true/isBuffering=true mientras MediaController
        // aún está despachando setMediaItems/prepare por IPC y reporta STATE_IDLE transitoriamente.
        val isOptimisticStartPending = SystemClock.elapsedRealtime() < awaitingPlayStartUntilMs &&
            controller.playbackState == Player.STATE_IDLE &&
            !controller.isPlaying
        val isBuffering = controller.playbackState == Player.STATE_BUFFERING || isOptimisticStartPending
        val effectivePlayWhenReady = controller.playWhenReady || isOptimisticStartPending

        if (effectiveItem != null && resolvedStreamHost == "NONE") {
            resolvedStreamHost = extractStreamHost(effectiveItem)
        }

        val queue = buildList {
            for (i in 0 until controller.mediaItemCount) {
                controller.getMediaItemAt(i).toPlayableItemOrNull()?.let(::add)
            }
        }
        val activeIndex = controller.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1

        _playbackProgress.value = PlaybackProgress(
            positionMs = positionMs,
            durationMs = durationMs,
            isLive = isLive
        )

        _playbackState.update { current ->
            val updated = current.copy(
                currentItem = domainItem ?: current.currentItem,
                isPlaying = controller.isPlaying,
                playWhenReady = effectivePlayWhenReady,
                isBuffering = isBuffering,
                hasPrevious = controller.hasPreviousMediaItem(),
                hasNext = controller.hasNextMediaItem(),
                queueItems = if (queue.isNotEmpty()) queue else current.queueItems,
                currentQueueIndex = if (queue.isNotEmpty()) activeIndex else current.currentQueueIndex,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode,
                errorMessage = if (clearError) null else current.errorMessage,
                isControllerConnected = controller.isConnected
            )
            updated.copy(
                signalPath = buildSignalPathInfo(updated),
                engineDiagnostics = buildEngineDiagnostics(controller)
            )
        }
        val latest = _playbackState.value
        widgetSnapshotStore.publishPlaybackState(latest.currentItem, latest.isPlaying)
    }

    private fun reportCommandUnavailable(commandName: String) {
        awaitingPlayStartUntilMs = 0L
        cancelIdleStartWatchdog()
        lastErrorDetail = "MISSING_COMMAND ($commandName)"
        Log.e(AUDIO_LOG_TAG, "MediaController missing required command: $commandName")
        val locCtx = context.cut33LocalizedContext()
        _playbackState.update { current ->
            current.copy(
                isPlaying = false,
                playWhenReady = false,
                isBuffering = false,
                errorMessage = locCtx.getString(R.string.error_playback_unavailable),
                engineDiagnostics = buildEngineDiagnostics(playerGateway)
            )
        }
    }

    private fun scheduleIdleStartWatchdog() {
        cancelIdleStartWatchdog()
        idleStartWatchdogJob = controllerScope.launch {
            delay(IDLE_START_WATCHDOG_MS)
            val controller = playerGateway
            if (controller != null &&
                controller.playbackState == Player.STATE_IDLE &&
                !controller.isPlaying &&
                _playbackState.value.playWhenReady
            ) {
                awaitingPlayStartUntilMs = 0L
                val reason = "SESSION_IDLE_TIMEOUT (items=${controller.mediaItemCount}, connected=${controller.isConnected})"
                lastErrorDetail = reason
                Log.e(AUDIO_LOG_TAG, "Playback stalled in STATE_IDLE: $reason")
                val currentItem = _playbackState.value.currentItem
                val locCtx = context.cut33LocalizedContext()
                _playbackState.update { current ->
                    current.copy(
                        isPlaying = false,
                        playWhenReady = false,
                        isBuffering = false,
                        errorMessage = locCtx.getString(
                            if (currentItem?.type == StreamType.LIVE_RADIO) {
                                R.string.error_playback_station_offline
                            } else {
                                R.string.error_playback_unavailable
                            }
                        ),
                        engineDiagnostics = buildEngineDiagnostics(controller)
                    )
                }
            }
        }
    }

    private fun cancelIdleStartWatchdog() {
        idleStartWatchdogJob?.cancel()
        idleStartWatchdogJob = null
    }

    private fun buildEngineDiagnostics(controller: PlayerGateway?): PlaybackEngineDiagnostics {
        val status = when {
            controller?.isConnected == true -> ControllerConnectionStatus.CONNECTED
            controllerStatus == ControllerConnectionStatus.FAILED -> ControllerConnectionStatus.FAILED
            else -> controllerStatus
        }
        val commandsSummary = if (controller == null || !controller.isConnected) {
            if (status == ControllerConnectionStatus.FAILED) "UNAVAILABLE" else "CHECKING"
        } else {
            val missing = buildList {
                if (!controller.isCommandAvailable(Player.COMMAND_PLAY_PAUSE)) add("PLAY")
                if (!controller.isCommandAvailable(Player.COMMAND_PREPARE)) add("PREP")
                if (!controller.isCommandAvailable(Player.COMMAND_SET_MEDIA_ITEM)) add("SET")
                if (!controller.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)) add("QUEUE")
            }
            if (missing.isEmpty()) "PLAY/PREP/SET OK" else "MISSING(${missing.joinToString(",")})"
        }
        return PlaybackEngineDiagnostics(
            controllerStatus = status,
            controllerFailureReason = controllerFailureReason,
            commandsSummary = commandsSummary,
            exoPlaybackState = controller?.playbackState ?: Player.STATE_IDLE,
            playWhenReady = controller?.playWhenReady ?: false,
            isPlaying = controller?.isPlaying ?: false,
            exoMediaItemCount = controller?.mediaItemCount ?: 0,
            resolvedStreamHost = resolvedStreamHost,
            lastErrorDetail = lastErrorDetail
        )
    }

    private fun extractStreamHost(item: PlayableItem?): String {
        val rawUrl = item?.streamUrl?.trim().orEmpty()
        if (rawUrl.isBlank()) return "NONE"
        val parsed = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return "NONE"
        val scheme = parsed.scheme?.lowercase(Locale.ROOT)
        if (scheme == "file" || (scheme == null && rawUrl.startsWith("/"))) {
            return "LOCAL_FILE"
        }
        return parsed.host?.takeIf { it.isNotBlank() } ?: "LOCAL_FILE"
    }

    private fun formatErrorDetail(error: PlaybackException): String {
        val causeMsg = error.cause?.message?.takeIf { it.isNotBlank() }
            ?: error.message?.takeIf { it.isNotBlank() }
        return if (causeMsg != null) {
            "${error.errorCodeName}: $causeMsg"
        } else {
            error.errorCodeName
        }
    }

    @OptIn(UnstableApi::class)
    private fun syncDspAndUsbRoute() {
        val state = _playbackState.value
        val item = state.currentItem
        val isLive = item?.type == StreamType.LIVE_RADIO
        val isActivePlayback = state.isPlaying && !state.isBuffering

        usbDirectAudioManager.updatePlaybackSession(
            usbDirectOptIn = latestPreferences.usbDirectModeOptIn,
            isActivelyPlaying = isActivePlayback,
            sampleRateHz = lastObservedSampleRateHz
        )

        val usbBitPerfect = latestUsbStatus.activeRoute == SignalOutputRoute.USB_BIT_PERFECT
        ebuR128AudioProcessor.updateConfig(
            EbuR128AudioProcessor.DspConfig(
                mode = latestPreferences.ebuR128Mode,
                isLiveStream = isLive,
                usbDirectActive = usbBitPerfect,
                albumGainDb = item?.metadata?.replayGainAlbumDb,
                trackGainDb = item?.metadata?.replayGainTrackDb
            )
        )
    }

    @OptIn(UnstableApi::class)
    private fun buildSignalPathInfo(state: PlaybackState): SignalPathInfo {
        val item = state.currentItem
        val isLive = item?.type == StreamType.LIVE_RADIO
        val dspConfig = ebuR128AudioProcessor.currentConfig()
        val reportedBitrate = lastObservedBitrateBps.takeIf { it > 0 }
            ?: item?.metadata?.bitrateKbps?.times(1000)
            ?: 0
        val codec = lastObservedCodecLabel.takeIf { it != "—" }
            ?: item?.metadata?.codec
            ?: "—"

        val nextItem = state.upcomingItems.firstOrNull()?.second
        val isPreloadNext = nextItem?.type == StreamType.ON_DEMAND_TRACK

        return SignalPathInfo(
            codecLabel = codec,
            mimeType = lastObservedMimeType,
            sampleRateHz = lastObservedSampleRateHz,
            bitrateBps = reportedBitrate,
            channelCount = lastObservedChannelCount,
            isLiveStream = isLive,
            ebuR128Mode = latestPreferences.ebuR128Mode,
            ebuR128Active = if (isRemoteCastActive) false else dspConfig.isNormalizationActive,
            ebuBypassedByLive = isLive,
            ebuBypassedByUsb = !isRemoteCastActive &&
                latestUsbStatus.activeRoute == SignalOutputRoute.USB_BIT_PERFECT,
            ebuAppliedGainDb = dspConfig.effectiveGainDb,
            outputRoute = latestUsbStatus.activeRoute,
            usbDeviceConnected = latestUsbStatus.usbDeviceConnected,
            usbDeviceName = latestUsbStatus.usbDeviceName,
            usbBitPerfectSupported = latestUsbStatus.bitPerfectSupportedByHal,
            isPreloadedNext = isPreloadNext,
            isRemoteCast = isRemoteCastActive,
            castDeviceName = activeCastDeviceName
        )
    }

    private fun updateCastRouteFromDeviceInfo(deviceInfo: DeviceInfo) {
        val remote = deviceInfo.playbackType == DeviceInfo.PLAYBACK_TYPE_REMOTE
        isRemoteCastActive = remote
        activeCastDeviceName = if (remote) {
            runCatching {
                MediaRouter.getInstance(context).selectedRoute.name?.toString()?.takeIf { it.isNotBlank() }
            }.getOrNull()
        } else {
            null
        }
    }

    private fun extractActiveAudioFormat(tracks: Tracks) {
        val selectedGroup = tracks.groups.firstOrNull { group ->
            group.type == C.TRACK_TYPE_AUDIO && group.isSelected
        } ?: return

        for (i in 0 until selectedGroup.length) {
            if (selectedGroup.isTrackSelected(i)) {
                val format = selectedGroup.getTrackFormat(i)
                lastObservedMimeType = format.sampleMimeType ?: format.containerMimeType
                lastObservedCodecLabel = mapMimeToCodecLabel(
                    sampleMime = format.sampleMimeType,
                    codecs = format.codecs
                )
                if (format.sampleRate != androidx.media3.common.Format.NO_VALUE && format.sampleRate > 0) {
                    lastObservedSampleRateHz = format.sampleRate
                }
                if (format.bitrate != androidx.media3.common.Format.NO_VALUE && format.bitrate > 0) {
                    lastObservedBitrateBps = format.bitrate
                }
                if (format.channelCount != androidx.media3.common.Format.NO_VALUE && format.channelCount > 0) {
                    lastObservedChannelCount = format.channelCount
                }
                return
            }
        }
    }

    private fun mapMimeToCodecLabel(sampleMime: String?, codecs: String?): String {
        val mime = sampleMime?.lowercase(Locale.ROOT).orEmpty()
        val codecTag = codecs?.lowercase(Locale.ROOT).orEmpty()
        return when {
            "flac" in mime || "flac" in codecTag -> "FLAC"
            "opus" in mime || "opus" in codecTag -> "Opus"
            "vorbis" in mime -> "Vorbis"
            "mp4a" in mime || "aac" in mime -> "AAC"
            "mpeg" in mime || "mp3" in codecTag -> "MP3"
            "alac" in mime -> "ALAC"
            "raw" in mime || "pcm" in mime -> "PCM"
            mime.isNotBlank() -> mime.substringAfter('/').uppercase(Locale.ROOT)
            else -> "—"
        }
    }

    private fun resolveDurationMs(controller: PlayerGateway, item: PlayableItem?): Long {
        val playerDuration = controller.duration
        if (playerDuration != C.TIME_UNSET && playerDuration > 0L) {
            return playerDuration
        }
        return item?.durationMs ?: 0L
    }

    private fun updateProgressPolling() {
        val state = _playbackState.value
        val shouldPoll = state.isPlaying

        if (!shouldPoll) {
            stopProgressPolling()
            return
        }

        if (progressPollingJob?.isActive == true) return

        progressPollingJob = controllerScope.launch {
            while (isActive) {
                val controller = playerGateway
                if (controller == null || !controller.isPlaying) break

                val currentItem = _playbackState.value.currentItem
                val now = System.currentTimeMillis()
                accumulateListenDelta(now)

                if (currentItem?.type == StreamType.LIVE_RADIO) {
                    if (now - lastTelemetryFlushWallMs >= TELEMETRY_FLUSH_INTERVAL_MS) {
                        flushActiveSessionTelemetry(isTrackCompleted = false)
                    }
                    delay(LIVE_TELEMETRY_POLL_INTERVAL_MS)
                } else {
                    val durationMs = resolveDurationMs(controller, currentItem)
                    val positionMs = controller.currentPosition.coerceAtLeast(0L)

                    _playbackProgress.value = PlaybackProgress(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        isLive = false
                    )
                    if (now - lastTelemetryFlushWallMs >= TELEMETRY_FLUSH_INTERVAL_MS) {
                        flushActiveSessionTelemetry(isTrackCompleted = false)
                    }
                    delay(PROGRESS_POLL_INTERVAL_MS)
                }
            }
        }
    }

    private fun stopProgressPolling() {
        progressPollingJob?.cancel()
        progressPollingJob = null
    }

    private fun resetSessionTelemetryFor(item: PlayableItem?, isPlayingNow: Boolean) {
        if (item == null) {
            activeSessionKey = null
            activeSessionItem = null
            activeListenedMs = 0L
            lastTelemetryTickWallMs = 0L
            lastTelemetryFlushWallMs = 0L
            return
        }
        val now = System.currentTimeMillis()
        activeSessionKey = "${item.id}_$now"
        activeSessionItem = item
        activeListenedMs = 0L
        lastTelemetryTickWallMs = if (isPlayingNow) now else 0L
        lastTelemetryFlushWallMs = 0L
    }

    private fun accumulateListenDelta(nowWallMs: Long) {
        val prevTick = lastTelemetryTickWallMs
        if (prevTick > 0L && nowWallMs > prevTick) {
            val delta = (nowWallMs - prevTick).coerceAtMost(10_000L)
            activeListenedMs += delta
        }
        if (playerGateway?.isPlaying == true) {
            lastTelemetryTickWallMs = nowWallMs
        }
    }

    private fun flushActiveSessionTelemetry(isTrackCompleted: Boolean) {
        val key = activeSessionKey ?: return
        val item = activeSessionItem ?: return
        val listened = activeListenedMs
        if (listened < 1_000L && !isTrackCompleted) return

        val stateSnapshot = _playbackState.value
        val progressSnapshot = _playbackProgress.value
        val contextItems = stateSnapshot.queueItems
        val posMs = progressSnapshot.positionMs
        val durMs = progressSnapshot.durationMs
        lastTelemetryFlushWallMs = System.currentTimeMillis()

        controllerScope.launch {
            runCatching {
                diaryRepository.recordPlaybackProgress(
                    sessionKey = key,
                    item = item,
                    albumContextItems = contextItems,
                    listenedMs = listened,
                    positionMs = posMs,
                    durationMs = durMs,
                    isTrackCompleted = isTrackCompleted
                )
            }
        }
    }

    private fun mapPlaybackError(error: PlaybackException, item: PlayableItem?): String {
        val locCtx = context.cut33LocalizedContext()
        val isRadio = item?.type == StreamType.LIVE_RADIO
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> {
                locCtx.getString(R.string.error_playback_network)
            }
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> {
                locCtx.getString(
                    if (isRadio) R.string.error_playback_station_offline
                    else R.string.error_playback_unavailable
                )
            }
            else -> {
                val base = locCtx.getString(
                    if (isRadio) R.string.error_playback_station_offline
                    else R.string.error_playback_unavailable
                )
                locCtx.getString(R.string.paren_label_format, base, error.errorCodeName)
            }
        }
    }

    @VisibleForTesting
    internal fun simulatePlaybackError(error: PlaybackException) {
        playerListener.onPlayerError(error)
    }

    companion object {
        private const val AUDIO_LOG_TAG = "Cut33Audio"
        private const val PROGRESS_POLL_INTERVAL_MS = 250L
        private const val LIVE_TELEMETRY_POLL_INTERVAL_MS = 2_500L
        private const val TELEMETRY_FLUSH_INTERVAL_MS = 5_000L
        private const val RESTART_TRACK_THRESHOLD_MS = 3_000L
        private const val MAX_CONNECT_ATTEMPTS = 3
        private const val CONNECT_RETRY_DELAY_MS = 250L
        private const val CONTROLLER_CONNECT_TIMEOUT_MS = 8_000L
        private const val STARTUP_CONTROLLER_DEFER_MS = 180L
        private const val OPTIMISTIC_START_WINDOW_MS = 4_000L
        private const val IDLE_START_WATCHDOG_MS = 8_000L
    }
}
