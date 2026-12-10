package com.sonorastream.app.domain.model

import androidx.compose.runtime.Immutable

/**
 * Metadatos reales enriquecidos provenientes de Audius API v1 o Radio Browser API.
 * Todos los campos son opcionales y reflejan exclusivamente datos devueltos por la fuente.
 */
@Immutable
data class PlayableItemMetadata(
    val artistId: String? = null,
    val artistHandle: String? = null,
    val genre: String? = null,
    val mood: String? = null,
    val tags: List<String> = emptyList(),
    val releaseDate: String? = null,
    val description: String? = null,
    val country: String? = null,
    val codec: String? = null,
    val bitrateKbps: Int? = null,
    val replayGainAlbumDb: Float? = null,
    val replayGainTrackDb: Float? = null
)

/**
 * Modelo de dominio unificado que abstrae canciones completas (Audius)
 * y emisoras de radio en vivo (Radio Browser) bajo un único contrato.
 */
@Immutable
data class PlayableItem(
    val id: String,
    val title: String,          // Título del track o nombre de la radio
    val subtitle: String,       // Artista en Audius o País/Género en Radio
    val artworkUrl: String,     // URL de portada HD o logo de emisora
    val streamUrl: String,      // Endpoint directo reproducible por ExoPlayer
    val durationMs: Long?,      // Duración real en tracks | null en radios en vivo
    val type: StreamType,       // Determina el comportamiento de controles en UI
    val metadata: PlayableItemMetadata = PlayableItemMetadata()
) {
    val isLive: Boolean
        get() = type == StreamType.LIVE_RADIO

    val legalSourceName: String
        get() = when (type) {
            StreamType.ON_DEMAND_TRACK -> "Audius Open Audio"
            StreamType.LIVE_RADIO -> "Radio Browser Live"
        }

    /** Código estable de archivo derivado del identificador real del corte o emisora. */
    val catalogCode: String
        get() {
            val numeric = (id.hashCode() and 0x7FFFFFFF) % 9000 + 1000
            val prefix = if (isLive) "R33" else "C33"
            return "$prefix·$numeric"
        }
}
