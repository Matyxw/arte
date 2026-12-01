package com.sonorastream.app.data.mapper

import com.sonorastream.app.data.remote.audius.AudiusConfig
import com.sonorastream.app.data.remote.audius.dto.AudiusTrackDto
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType

/**
 * Mapper puro de AudiusTrackDto hacia la entidad limpia de dominio PlayableItem.
 * Retorna null si el track no es reproducible o carece de campos obligatorios.
 */
fun AudiusTrackDto.toDomainOrNull(): PlayableItem? {
    val cleanId = id.trim()
    val cleanTitle = title.trim()

    if (!isStreamable || cleanId.isEmpty() || cleanTitle.isEmpty()) {
        return null
    }

    val artistName = user?.name?.trim().orEmpty().ifEmpty {
        user?.handle?.trim().orEmpty().ifEmpty { "Artista Independiente" }
    }

    val bestArtworkUrl = artwork?.medium
        ?: artwork?.large
        ?: artwork?.small
        ?: ""

    val durationMs = durationSeconds
        ?.takeIf { it > 0L }
        ?.times(1000L)

    return PlayableItem(
        id = "audius_$cleanId",
        title = cleanTitle,
        subtitle = artistName,
        artworkUrl = bestArtworkUrl,
        streamUrl = AudiusConfig.buildStreamUrl(cleanId),
        durationMs = durationMs,
        type = StreamType.ON_DEMAND_TRACK
    )
}
