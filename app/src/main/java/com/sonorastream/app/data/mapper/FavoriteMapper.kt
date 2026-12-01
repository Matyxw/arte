package com.sonorastream.app.data.mapper

import com.sonorastream.app.data.local.entity.FavoriteItemEntity
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType

/**
 * Convierte una entidad persistida en Room al modelo de dominio PlayableItem.
 */
fun FavoriteItemEntity.toDomain(): PlayableItem {
    val parsedType = runCatching { StreamType.valueOf(streamType) }
        .getOrDefault(StreamType.ON_DEMAND_TRACK)

    return PlayableItem(
        id = id,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = durationMs,
        type = parsedType
    )
}

/**
 * Convierte un PlayableItem del dominio en una entidad persistible en Room.
 */
fun PlayableItem.toFavoriteEntity(
    addedAtEpochMs: Long = System.currentTimeMillis()
): FavoriteItemEntity {
    return FavoriteItemEntity(
        id = id,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = durationMs,
        streamType = type.name,
        addedAtEpochMs = addedAtEpochMs
    )
}
