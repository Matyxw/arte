package com.sonorastream.app.domain.model

/**
 * Modelo de dominio unificado que abstrae canciones completas (Audius)
 * y emisoras de radio en vivo (Radio Browser) bajo un único contrato.
 */
data class PlayableItem(
    val id: String,
    val title: String,          // Título del track o nombre de la radio
    val subtitle: String,       // Artista en Audius o País/Género en Radio
    val artworkUrl: String,     // URL de portada HD o logo de emisora
    val streamUrl: String,      // Endpoint directo reproducible por ExoPlayer
    val durationMs: Long?,      // Duración real en tracks | null en radios en vivo
    val type: StreamType        // Determina el comportamiento de controles en UI
) {
    val isLive: Boolean
        get() = type == StreamType.LIVE_RADIO

    val legalSourceName: String
        get() = when (type) {
            StreamType.ON_DEMAND_TRACK -> "Audius Open Audio"
            StreamType.LIVE_RADIO -> "Radio Browser Live"
        }
}
