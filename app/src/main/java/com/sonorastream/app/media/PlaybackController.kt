package com.sonorastream.app.media

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fachada reactiva (Facade Pattern) entre AndroidX Media3 MediaController
 * y los ViewModels de Jetpack Compose.
 *
 * Centraliza el ciclo de conexión asíncrona contra MusicPlaybackService,
 * garantiza todas las invocaciones a Player en el Main Thread y expone un
 * único StateFlow<PlaybackState> inmutable.
 */
@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val controllerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val connectionMutex = Mutex()

    private var mediaController: MediaController? = null
    private var progressPollingJob: Job? = null

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val playerListener = object : Player.Listener {

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncStateFromPlayer(clearError = true)
            updateProgressPolling()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncStateFromPlayer()
            updateProgressPolling()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncStateFromPlayer()
            updateProgressPolling()
        }

        override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
            syncStateFromPlayer()
        }

        override fun onPlayerError(error: PlaybackException) {
            val friendlyMessage = mapPlaybackError(error, _playbackState.value.currentItem)
            _playbackState.update { current ->
                current.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = friendlyMessage
                )
            }
            stopProgressPolling()
        }
    }

    init {
        // Inicia conexión temprana para recuperar una sesión ya activa si la app se reabre
        controllerScope.launch {
            ensureController()
        }
    }

    /**
     * Carga una cola completa (lista de canciones o radios) y comienza
     * a reproducir desde el índice seleccionado.
     */
    fun playQueue(items: List<PlayableItem>, startIndex: Int = 0) {
        if (items.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)

        controllerScope.launch {
            val controller = ensureController() ?: return@launch
            val mediaItems = items.map { it.toMediaItem() }

            _playbackState.update { current ->
                current.copy(
                    currentItem = items[safeIndex],
                    isBuffering = true,
                    errorMessage = null,
                    currentPositionMs = 0L,
                    durationMs = items[safeIndex].durationMs ?: 0L
                )
            }

            controller.setMediaItems(mediaItems, safeIndex, C.TIME_UNSET)
            controller.prepare()
            controller.play()
        }
    }

    /**
     * Atajo para reproducir un único PlayableItem como cola de un elemento.
     */
    fun playItem(item: PlayableItem) {
        playQueue(items = listOf(item), startIndex = 0)
    }

    /**
     * Alterna entre reproducción y pausa. Si hubo un error previo o la pista
     * finalizó, prepara nuevamente el stream antes de reproducir.
     */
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

    /**
     * Desplaza la posición de reproducción en tracks bajo demanda (VOD).
     * Ignorado automáticamente en radios en vivo para evitar desincronizaciones.
     */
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

    /**
     * Comportamiento estándar Spotify: si la canción VOD supera los 3 segundos,
     * reinicia la pista actual; en caso contrario salta al ítem anterior.
     */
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

    /**
     * Establece o reutiliza de forma segura la conexión con MusicPlaybackService.
     */
    private suspend fun ensureController(): MediaController? {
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

                _playbackState.update { it.copy(isControllerConnected = true) }
                syncStateFromPlayer()
                updateProgressPolling()
                controller
            } catch (e: Exception) {
                _playbackState.update {
                    it.copy(
                        isControllerConnected = false,
                        isBuffering = false,
                        errorMessage = "No se pudo conectar con el servicio de audio."
                    )
                }
                null
            }
        }
    }

    private fun syncStateFromPlayer(clearError: Boolean = false) {
        val controller = mediaController ?: return
        val domainItem = controller.currentMediaItem?.toPlayableItemOrNull()
        val isLive = domainItem?.type == StreamType.LIVE_RADIO

        val durationMs = if (isLive) 0L else resolveDurationMs(controller, domainItem)
        val positionMs = if (isLive) 0L else controller.currentPosition.coerceAtLeast(0L)
        val isBuffering = controller.playbackState == Player.STATE_BUFFERING

        _playbackState.update { current ->
            current.copy(
                currentItem = domainItem ?: current.currentItem,
                isPlaying = controller.isPlaying,
                isBuffering = isBuffering,
                currentPositionMs = positionMs,
                durationMs = durationMs,
                hasPrevious = controller.hasPreviousMediaItem(),
                hasNext = controller.hasNextMediaItem(),
                errorMessage = if (clearError) null else current.errorMessage,
                isControllerConnected = controller.isConnected
            )
        }
    }

    private fun resolveDurationMs(controller: MediaController, item: PlayableItem?): Long {
        val playerDuration = controller.duration
        if (playerDuration != C.TIME_UNSET && playerDuration > 0L) {
            return playerDuration
        }
        return item?.durationMs ?: 0L
    }

    /**
     * Actualiza el slider cada 250ms únicamente mientras suena una pista VOD.
     * Evita consumo innecesario de CPU/batería en pausa o durante radios en vivo.
     */
    private fun updateProgressPolling() {
        val state = _playbackState.value
        val shouldPoll = state.isPlaying && !state.isLiveStream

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
                if (currentItem?.type == StreamType.LIVE_RADIO) break

                val durationMs = resolveDurationMs(controller, currentItem)
                val positionMs = controller.currentPosition.coerceAtLeast(0L)

                _playbackState.update { current ->
                    current.copy(
                        currentPositionMs = positionMs,
                        durationMs = durationMs
                    )
                }
                delay(PROGRESS_POLL_INTERVAL_MS)
            }
        }
    }

    private fun stopProgressPolling() {
        progressPollingJob?.cancel()
        progressPollingJob = null
    }

    private fun mapPlaybackError(error: PlaybackException, item: PlayableItem?): String {
        val isRadio = item?.type == StreamType.LIVE_RADIO
        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> {
                "Error de red al reproducir. Verificá tu conexión a internet."
            }
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> {
                if (isRadio) {
                    "Esta emisora no está transmitiendo en este momento. Probá con otra radio."
                } else {
                    "El stream de audio no está disponible temporalmente."
                }
            }
            else -> {
                if (isRadio) {
                    "No se pudo sintonizar la emisora (${error.errorCodeName})."
                } else {
                    "Error al reproducir la pista (${error.errorCodeName})."
                }
            }
        }
    }

    companion object {
        private const val PROGRESS_POLL_INTERVAL_MS = 250L
        private const val RESTART_TRACK_THRESHOLD_MS = 3_000L
    }
}
