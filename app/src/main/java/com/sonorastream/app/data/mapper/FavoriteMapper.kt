package com.sonorastream.app.data.mapper

import com.sonorastream.app.data.local.entity.FavoriteItemEntity
import com.sonorastream.app.data.local.entity.OfflineDownloadEntity
import com.sonorastream.app.data.local.entity.PlaylistTrackEntity
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.OfflineDownloadStatus
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.PlayableItemMetadata
import com.sonorastream.app.domain.model.StreamType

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
        type = parsedType,
        metadata = PlayableItemMetadata(
            artistId = artistId,
            artistHandle = artistHandle,
            genre = genre,
            releaseDate = releaseDate,
            description = description,
            country = country,
            codec = codec,
            bitrateKbps = bitrateKbps
        )
    )
}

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
        addedAtEpochMs = addedAtEpochMs,
        artistId = metadata.artistId,
        artistHandle = metadata.artistHandle,
        genre = metadata.genre,
        releaseDate = metadata.releaseDate,
        description = metadata.description,
        country = metadata.country,
        codec = metadata.codec,
        bitrateKbps = metadata.bitrateKbps
    )
}

fun PlaylistTrackEntity.toDomain(): PlayableItem {
    val parsedType = runCatching { StreamType.valueOf(streamType) }
        .getOrDefault(StreamType.ON_DEMAND_TRACK)

    return PlayableItem(
        id = trackId,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = durationMs,
        type = parsedType,
        metadata = PlayableItemMetadata(
            artistId = artistId,
            artistHandle = artistHandle,
            genre = genre,
            releaseDate = releaseDate,
            description = description,
            country = country,
            codec = codec,
            bitrateKbps = bitrateKbps
        )
    )
}

fun PlayableItem.toPlaylistTrackEntity(
    playlistId: String,
    sortOrder: Int,
    addedAtEpochMs: Long = System.currentTimeMillis()
): PlaylistTrackEntity {
    return PlaylistTrackEntity(
        playlistId = playlistId,
        trackId = id,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = durationMs,
        streamType = type.name,
        artistId = metadata.artistId,
        artistHandle = metadata.artistHandle,
        genre = metadata.genre,
        releaseDate = metadata.releaseDate,
        description = metadata.description,
        country = metadata.country,
        codec = metadata.codec,
        bitrateKbps = metadata.bitrateKbps,
        sortOrder = sortOrder,
        addedAtEpochMs = addedAtEpochMs
    )
}

fun OfflineDownloadEntity.toDomain(): OfflineDownloadItem {
    val parsedStatus = runCatching { OfflineDownloadStatus.valueOf(status) }
        .getOrDefault(OfflineDownloadStatus.NONE)

    val item = PlayableItem(
        id = trackId,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = durationMs,
        type = StreamType.ON_DEMAND_TRACK,
        metadata = PlayableItemMetadata(
            artistId = artistId,
            artistHandle = artistHandle,
            genre = genre,
            releaseDate = releaseDate,
            description = description,
            codec = codec,
            bitrateKbps = bitrateKbps
        )
    )
    return OfflineDownloadItem(
        item = item,
        status = parsedStatus,
        progressPercent = progressPercent,
        bytesDownloaded = bytesDownloaded,
        totalBytes = totalBytes,
        localFilePath = localFilePath
    )
}

fun com.sonorastream.app.data.local.entity.AtrilPinEntity.toDomain(): com.sonorastream.app.domain.model.AtrilSlot {
    val parsedType = runCatching { StreamType.valueOf(streamType) }
        .getOrDefault(StreamType.ON_DEMAND_TRACK)

    val item = PlayableItem(
        id = itemId,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = durationMs,
        type = parsedType,
        metadata = PlayableItemMetadata(
            artistId = artistId,
            artistHandle = artistHandle,
            genre = genre,
            releaseDate = releaseDate,
            description = description,
            country = country,
            codec = codec,
            bitrateKbps = bitrateKbps
        )
    )
    return com.sonorastream.app.domain.model.AtrilSlot(
        slotIndex = slotIndex,
        item = item,
        pinnedAtEpochMs = pinnedAtEpochMs
    )
}

fun PlayableItem.toAtrilPinEntity(
    slotIndex: Int,
    pinnedAtEpochMs: Long = System.currentTimeMillis()
): com.sonorastream.app.data.local.entity.AtrilPinEntity {
    return com.sonorastream.app.data.local.entity.AtrilPinEntity(
        slotIndex = slotIndex,
        itemId = id,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = durationMs,
        streamType = type.name,
        artistId = metadata.artistId,
        artistHandle = metadata.artistHandle,
        genre = metadata.genre,
        releaseDate = metadata.releaseDate,
        description = metadata.description,
        country = metadata.country,
        codec = metadata.codec,
        bitrateKbps = metadata.bitrateKbps,
        pinnedAtEpochMs = pinnedAtEpochMs
    )
}

fun com.sonorastream.app.data.local.entity.DiaryEntryEntity.toDomain(): com.sonorastream.app.domain.model.DiaryEntry {
    val parsedType = runCatching { StreamType.valueOf(streamType) }
        .getOrDefault(StreamType.ON_DEMAND_TRACK)
    val parsedFormat = runCatching { com.sonorastream.app.domain.model.ListenFormat.valueOf(format) }
        .getOrDefault(com.sonorastream.app.domain.model.ListenFormat.DIGITAL)

    return com.sonorastream.app.domain.model.DiaryEntry(
        id = id,
        itemId = itemId,
        canonicalKey = canonicalKey,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        streamType = parsedType,
        artistId = artistId,
        artistHandle = artistHandle,
        genre = genre,
        releaseDate = releaseDate,
        codec = codec,
        bitrateKbps = bitrateKbps,
        durationMs = durationMs,
        format = parsedFormat,
        note = note,
        isAutoLogged = isAutoLogged,
        isFirstPressing = isFirstPressing,
        firstPressingNumber = firstPressingNumber,
        loggedAtEpochMs = loggedAtEpochMs,
        yearMonth = yearMonth
    )
}
