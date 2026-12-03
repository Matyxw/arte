package com.sonorastream.app.media

import android.content.ComponentName
import android.content.Context
import androidx.annotation.OptIn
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
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fachada reactiva entre AndroidX Media3 MediaController, la cadena DSP/USB
 * y los ViewModels de Jetpack Compose.
 */
@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioPreferencesRepository: AudioPreferencesRepository,
    private val usbDirectAudioManager: UsbDirectAudioManager,
    @OptIn(UnstableApi::class) private val ebuR128AudioProcessor: EbuR128AudioProcessor,
    private val sonicLogoPlayer: SonicLogoPlayer,
    private val diaryRepository: DiaryRepository,
    private val widgetSnapshotStore: Cut33WidgetSnapshotStore
) {

    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val connectionMutex = Mutex()

    private var mediaController: MediaController? = null
    private var progressPollingJob: Job? = null

    private var latestPreferences = AudioPreferences()
    private var latestUsbStatus = UsbAudioStatus()
    private var lastObservedCodecLabel = "—"
    private var lastObservedMimeType: String? = null
    private var lastObservedSampleRateHz = 0
    private var lastObservedBitrateBps = 0
    private var lastObservedChannelCount = 0
    private var isRemoteCastActive = false
    private var activeCastDeviceName: String? = null

    // Estado de telemetría Capa 1 / Capa 2 (sin duplicar por pausas ni reanudaciones)
    private var activeSessionKey: String? = null
    private var activeSessionItem: PlayableItem? = null
    private var activeListenedMs: Long = 0L
    private var lastTelemetryTickWallMs: Long = 0L
    private var lastTelemetryFlushWallMs: Long = 0L

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val playerListener = object : Player.Listener {

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val prevItem = activeSessionItem
            val currentState = _playbackState.value
            val prevCompleted = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                (prevItem?.type == StreamType.ON_DEMAND_TRACK &&
                    currentState.durationMs > 0L &&
                    currentState.currentPositionMs >= (currentState.durationMs * 0.85).toLong())
            flushActiveSessionTelemetry(isTrackCompleted = prevCompleted)

            syncStateFromPlayer(clearError = true)
            resetSessionTelemetryFor(_playbackState.value.currentItem, mediaController?.isPlaying == true)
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

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val now = System.currentTimeMillis()
            if (isPlaying) {
                if (activeSessionKey == null) {
                    val domain = mediaController?.currentMediaItem?.toPlayableItemOrNull()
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
            accumulateListenDelta(System.currentTimeMillis())
            lastTelemetryTickWallMs = 0L
            flushActiveSessionTelemetry(isTrackCompleted = false)
            val friendlyMessage = mapPlaybackError(error, _playbackState.value.currentItem)
            _playbackState.update { current ->
                current.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = friendlyMessage
                )
            }
            widgetSnapshotStore.publishPlaybackState(_playbackState.value.currentItem, false)
            usbDirectAudioManager.releasePreferredAttributes()
            stopProgressPolling()
        }
    }

    init {
        controllerScope.launch {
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
        executePlayQueue(items = listOf(item), startIndex = 0, markManualQueue = false)
    }

    fun playNext(item: PlayableItem) {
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
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            if (index !in 0 until controller.mediaItemCount) return@launch
            _playbackState.update { it.copy(errorMessage = null, isBuffering = true) }
            controller.seekTo(index, 0L)
            controller.prepare()
            controller.play()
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
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.mediaItemCount == 0) return@launch

            if (controller.isPlaying) {
                controller.pause()
            } else {
                _playbackState.update { it.copy(errorMessage = null) }
                if (controller.playbackState == Player.STATE_IDLE) {
                    controller.prepare()
                } else if (controller.playbackState == Player.STATE_ENDED) {
                    controller.seekTo(0L)
                }
                controller.play()
            }
        }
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
            _playbackState.update { it.copy(currentPositionMs = clampedPosition) }
        }
    }

    fun seekBy(deltaMs: Long) {
        val current = _playbackState.value
        if (current.isLiveStream) return
        val target = (current.currentPositionMs + deltaMs).coerceIn(0L, current.durationMs.coerceAtLeast(0L))
        seekTo(target)
    }

    fun skipToNext() {
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            if (controller.hasNextMediaItem()) {
                _playbackState.update { it.copy(errorMessage = null, isBuffering = true) }
                controller.seekToNextMediaItem()
                controller.prepare()
                controller.play()
            }
        }
    }

    fun skipToPrevious() {
        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            val currentItem = _playbackState.value.currentItem

            if (currentItem?.type == StreamType.ON_DEMAND_TRACK &&
                controller.currentPosition > RESTART_TRACK_THRESHOLD_MS
            ) {
                controller.seekTo(0L)
                _playbackState.update { it.copy(currentPositionMs = 0L) }
                return@launch
            }

            if (controller.hasPreviousMediaItem()) {
                _playbackState.update { it.copy(errorMessage = null, isBuffering = true) }
                controller.seekToPreviousMediaItem()
                controller.prepare()
                controller.play()
            }
        }
    }

    fun clearError() {
        _playbackState.update { it.copy(errorMessage = null) }
    }

    private fun executePlayQueue(
        items: List<PlayableItem>,
        startIndex: Int,
        markManualQueue: Boolean
    ) {
        if (items.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        lastObservedCodecLabel = items[safeIndex].metadata.codec ?: "—"
        lastObservedMimeType = null
        lastObservedSampleRateHz = 0
        lastObservedBitrateBps = (items[safeIndex].metadata.bitrateKbps ?: 0) * 1000
        lastObservedChannelCount = 0

        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            val mediaItems = items.map { it.toMediaItem() }

            _playbackState.update { current ->
                val updated = current.copy(
                    currentItem = items[safeIndex],
                    isBuffering = true,
                    errorMessage = null,
                    currentPositionMs = 0L,
                    durationMs = items[safeIndex].durationMs ?: 0L,
                    queueItems = items,
                    currentQueueIndex = safeIndex,
                    hasManualQueue = markManualQueue
                )
                updated.copy(signalPath = buildSignalPathInfo(updated))
            }

            sonicLogoPlayer.playIfOptedIn(latestPreferences.sonicLogoEnabled)
            syncDspAndUsbRoute()
            controller.setMediaItems(mediaItems, safeIndex, C.TIME_UNSET)
            controller.prepare()
            controller.play()
        }
    }

    private suspend fun ensureController(showErrorOnFailure: Boolean = true): MediaController? {
        mediaController?.let { existing ->
            if (existing.isConnected) return existing
        }

        return connectionMutex.withLock {
            mediaController?.let { existing ->
                if (existing.isConnected) return@withLock existing
            }

            try {
                val sessionToken = SessionToken(
                    context,
                    ComponentName(context, MusicPlaybackService::class.java)
                )
                val controller = MediaController.Builder(context, sessionToken)
                    .buildAsync()
                    .await()

                controller.addListener(playerListener)
                mediaController = controller

                _playbackState.update { it.copy(isControllerConnected = true, errorMessage = null) }
                extractActiveAudioFormat(controller.currentTracks)
                syncStateFromPlayer()
                updateProgressPolling()
                syncDspAndUsbRoute()
                controller
            } catch (e: Exception) {
                _playbackState.update { current ->
                    current.copy(
                        isControllerConnected = false,
                        isBuffering = false,
                        errorMessage = if (showErrorOnFailure) {
                            context.cut33LocalizedContext().getString(R.string.error_playback_unavailable)
                        } else {
                            current.errorMessage
                        }
                    )
                }
                null
            }
        }
    }

    private fun syncStateFromPlayer(clearError: Boolean = false) {
        val controller = mediaController ?: return
        updateCastRouteFromDeviceInfo(controller.deviceInfo)
        val domainItem = controller.currentMediaItem?.toPlayableItemOrNull()
        val isLive = domainItem?.type == StreamType.LIVE_RADIO

        val durationMs = if (isLive) 0L else resolveDurationMs(controller, domainItem)
        val positionMs = if (isLive) 0L else controller.currentPosition.coerceAtLeast(0L)
        val isBuffering = controller.playbackState == Player.STATE_BUFFERING

        val queue = buildList {
            for (i in 0 until controller.mediaItemCount) {
                controller.getMediaItemAt(i).toPlayableItemOrNull()?.let(::add)
            }
        }
        val activeIndex = controller.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1

        _playbackState.update { current ->
            val updated = current.copy(
                currentItem = domainItem ?: current.currentItem,
                isPlaying = controller.isPlaying,
                isBuffering = isBuffering,
                currentPositionMs = positionMs,
                durationMs = durationMs,
                hasPrevious = controller.hasPreviousMediaItem(),
                hasNext = controller.hasNextMediaItem(),
                queueItems = if (queue.isNotEmpty()) queue else current.queueItems,
                currentQueueIndex = if (queue.isNotEmpty()) activeIndex else current.currentQueueIndex,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode,
                errorMessage = if (clearError) null else current.errorMessage,
                isControllerConnected = controller.isConnected
            )
            updated.copy(signalPath = buildSignalPathInfo(updated))
        }
        val latest = _playbackState.value
        widgetSnapshotStore.publishPlaybackState(latest.currentItem, latest.isPlaying)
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

    private fun resolveDurationMs(controller: MediaController, item: PlayableItem?): Long {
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
                val controller = mediaController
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

                    _playbackState.update { current ->
                        current.copy(
                            currentPositionMs = positionMs,
                            durationMs = durationMs
                        )
                    }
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
        if (mediaController?.isPlaying == true) {
            lastTelemetryTickWallMs = nowWallMs
        }
    }

    private fun flushActiveSessionTelemetry(isTrackCompleted: Boolean) {
        val key = activeSessionKey ?: return
        val item = activeSessionItem ?: return
        val listened = activeListenedMs
        if (listened < 1_000L && !isTrackCompleted) return

        val stateSnapshot = _playbackState.value
        val contextItems = stateSnapshot.queueItems
        val posMs = stateSnapshot.currentPositionMs
        val durMs = stateSnapshot.durationMs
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

    companion object {
        private const val PROGRESS_POLL_INTERVAL_MS = 250L
        private const val LIVE_TELEMETRY_POLL_INTERVAL_MS = 2_500L
        private const val TELEMETRY_FLUSH_INTERVAL_MS = 5_000L
        private const val RESTART_TRACK_THRESHOLD_MS = 3_000L
    }
}
