package com.sonorastream.app.media

import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType

/**
 * Estado inmutable del motor multimedia expuesto hacia la capa de presentación
 * mediante StateFlow (flujo unidireccional de datos - UDF).
 */
data class PlaybackState(
    val currentItem: PlayableItem? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasPrevious: Boolean = false,
    val hasNext: Boolean = false,
    val errorMessage: String? = null,
    val isControllerConnected: Boolean = false
) {
    /** Indica si el ítem actual es una emisión continua en vivo (Radio Browser). */
    val isLiveStream: Boolean
        get() = currentItem?.type == StreamType.LIVE_RADIO

    /** Progreso normalizado [0f..1f] para renderizar barras de progreso VOD. */
    val progressFraction: Float
        get() = if (isLiveStream || durationMs <= 0L) {
            0f
        } else {
            (currentPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }
}
