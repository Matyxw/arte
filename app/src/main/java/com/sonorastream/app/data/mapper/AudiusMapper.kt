package com.sonorastream.app.data.mapper

import com.sonorastream.app.data.remote.audius.AudiusConfig
import com.sonorastream.app.data.remote.audius.dto.AudiusPlaylistDto
import com.sonorastream.app.data.remote.audius.dto.AudiusTrackDto
import com.sonorastream.app.data.remote.audius.dto.AudiusUserDto
import com.sonorastream.app.domain.model.ArtistCollection
import com.sonorastream.app.domain.model.ArtistProfile
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.PlayableItemMetadata
import com.sonorastream.app.domain.model.StreamType

/**
 * Mappers puros de Audius DTOs hacia modelos de dominio reales de CUT 33.
 */
fun AudiusTrackDto.toDomainOrNull(
    artistFallback: String = "Independent Artist"
): PlayableItem? {
    val cleanId = id.trim()
    val cleanTitle = title.trim()

    if (!isStreamable || cleanId.isEmpty() || cleanTitle.isEmpty()) {
        return null
    }

    val artistId = user?.id?.trim()?.takeIf { it.isNotEmpty() }
    val cleanHandle = user?.handle?.trim()?.removePrefix("@")?.takeIf { it.isNotEmpty() }
    val artistName = user?.name?.trim().orEmpty().ifEmpty {
        cleanHandle ?: artistFallback
    }

    val bestArtworkUrl = artwork?.large
        ?: artwork?.medium
        ?: artwork?.small
        ?: ""

    val durationMs = durationSeconds
        ?.takeIf { it > 0L }
        ?.times(1000L)

    val parsedTags = tags
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it.isNotEmpty() }
        ?.distinct()
        ?: emptyList()

    val cleanReleaseDate = releaseDate
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.take(10)

    return PlayableItem(
        id = "audius_$cleanId",
        title = cleanTitle,
        subtitle = artistName,
        artworkUrl = bestArtworkUrl,
        streamUrl = AudiusConfig.buildStreamUrl(cleanId),
        durationMs = durationMs,
        type = StreamType.ON_DEMAND_TRACK,
        metadata = PlayableItemMetadata(
            artistId = artistId,
            artistHandle = cleanHandle?.let { "@$it" },
            genre = genre?.trim()?.takeIf { it.isNotEmpty() },
            mood = mood?.trim()?.takeIf { it.isNotEmpty() },
            tags = parsedTags,
            releaseDate = cleanReleaseDate,
            description = description?.trim()?.takeIf { it.isNotEmpty() }
        )
    )
}

fun AudiusUserDto.toArtistProfileOrNull(): ArtistProfile? {
    val cleanId = id.trim()
    val cleanHandle = handle.trim().removePrefix("@")
    val cleanName = name.trim().ifEmpty { cleanHandle }
    if (cleanId.isEmpty() || cleanName.isEmpty()) return null

    val avatar = profilePicture?.large
        ?: profilePicture?.medium
        ?: profilePicture?.small
        ?: ""

    val cover = coverPhoto?.large
        ?: coverPhoto?.small
        ?: ""

    return ArtistProfile(
        id = cleanId,
        name = cleanName,
        handle = cleanHandle,
        bio = bio?.trim()?.takeIf { it.isNotEmpty() },
        location = location?.trim()?.takeIf { it.isNotEmpty() },
        isVerified = isVerified,
        avatarUrl = avatar,
        coverPhotoUrl = cover
    )
}

fun AudiusPlaylistDto.toArtistCollectionOrNull(
    artistFallback: String = "Independent Artist"
): ArtistCollection? {
    val cleanId = id.trim()
    val cleanTitle = playlistName.trim()
    if (cleanId.isEmpty() || cleanTitle.isEmpty()) return null

    val mappedTracks = tracks.mapNotNull { it.toDomainOrNull(artistFallback) }
    val artworkUrl = artwork?.large
        ?: artwork?.medium
        ?: artwork?.small
        ?: mappedTracks.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl
        ?: ""

    val count = maxOf(mappedTracks.size, playlistContents.size)

    return ArtistCollection(
        id = cleanId,
        title = cleanTitle,
        isAlbum = isAlbum,
        artworkUrl = artworkUrl,
        trackCount = count,
        tracks = mappedTracks,
        releaseDate = releaseDate?.trim()?.takeIf { it.isNotEmpty() }?.take(10)
    )
}
