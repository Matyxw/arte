package com.sonorastream.app.domain.model

/**
 * Discriminador del tipo de flujo de audio que gobierna el comportamiento
 * tanto del motor ExoPlayer como de los controles en Jetpack Compose.
 */
enum class StreamType {
    /** Pista completa bajo demanda (Audius VOD) con duración finita y seek habilitado. */
    ON_DEMAND_TRACK,

    /** Emisión continua 24/7 en vivo (Radio Browser) sin barra de progreso finita. */
    LIVE_RADIO
}
