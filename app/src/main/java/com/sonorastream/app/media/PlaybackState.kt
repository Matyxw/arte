package com.sonorastream.app.media

import androidx.compose.runtime.Immutable
import androidx.media3.common.Player
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType

/**
 * Progreso temporal separado de PlaybackState para que el polling de 250 ms
 * solo recomponga el scrubber/barra fina de progreso sin invalidar el resto de la UI.
 */
@Immutable
data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isLive: Boolean = false
) {
    val progressFraction: Float
        get() = if (isLive || durationMs <= 0L) {
            0f
        } else {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }
}

enum class ControllerConnectionStatus {
    CONNECTING,
    CONNECTED,
    FAILED
}

/**
 * Telemetría en tiempo real de MediaController, MediaSession y ExoPlayer
 * expuesta al fondo de Ruta de Señal para diagnóstico directo en dispositivo.
 */
@Immutable
data class PlaybackEngineDiagnostics(
    val controllerStatus: ControllerConnectionStatus = ControllerConnectionStatus.CONNECTING,
    val controllerFailureReason: String? = null,
    val commandsSummary: String = "CHECKING",
    val exoPlaybackState: Int = Player.STATE_IDLE,
    val playWhenReady: Boolean = false,
    val isPlaying: Boolean = false,
    val exoMediaItemCount: Int = 0,
    val resolvedStreamHost: String = "NONE",
    val lastErrorDetail: String = "—"
)

/**
 * Estado estructural inmutable del motor multimedia expuesto hacia la capa de presentación
 * mediante StateFlow (flujo unidireccional de datos - UDF).
 * No incluye ticks de progreso por frame/timer para evitar recomposiciones globales.
 */
@Immutable
data class PlaybackState(
    val currentItem: PlayableItem? = null,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val isBuffering: Boolean = false,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val queueItems: List<PlayableItem> = emptyList(),
    val currentQueueIndex: Int = -1,
    val hasManualQueue: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val signalPath: SignalPathInfo = SignalPathInfo(),
    val pendingQueueConfirmation: PendingQueueRequest? = null,
    val errorMessage: String? = null,
    val isControllerConnected: Boolean = false,
    val engineDiagnostics: PlaybackEngineDiagnostics = PlaybackEngineDiagnostics()
) {
    /** Indica si el reproductor está sonando o iniciando/cargando reproducción activa. */
    val isActivelyPlayingOrBuffering: Boolean
        get() = isPlaying || (playWhenReady && isBuffering)

    /** Alias claro para errores de reproducción mostrados en la UI. */
    val playbackError: String?
        get() = errorMessage

    /** Indica si el ítem actual es una emisión continua en vivo (Radio Browser). */
    val isLiveStream: Boolean
        get() = currentItem?.type == StreamType.LIVE_RADIO

    /** Cortes pendientes después del actual dentro de la cola activa. */
    val upcomingItems: List<Pair<Int, PlayableItem>>
        get() {
            if (currentQueueIndex < 0 || currentQueueIndex >= queueItems.lastIndex) return emptyList()
            return (currentQueueIndex + 1..queueItems.lastIndex).map { idx ->
                idx to queueItems[idx]
            }
        }
}
