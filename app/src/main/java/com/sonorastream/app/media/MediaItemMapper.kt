package com.sonorastream.app.media

import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.PlayableItemMetadata
import com.sonorastream.app.domain.model.StreamType

private object MediaItemExtraKeys {
    const val ITEM_ID = "sonora_item_id"
    const val STREAM_URL = "sonora_stream_url"
    const val ARTWORK_URL = "sonora_artwork_url"
    const val DURATION_MS = "sonora_duration_ms"
    const val STREAM_TYPE = "sonora_stream_type"
    const val ARTIST_ID = "cut33_artist_id"
    const val ARTIST_HANDLE = "cut33_artist_handle"
    const val GENRE = "cut33_genre"
    const val MOOD = "cut33_mood"
    const val TAGS = "cut33_tags"
    const val RELEASE_DATE = "cut33_release_date"
    const val DESCRIPTION = "cut33_description"
    const val COUNTRY = "cut33_country"
    const val CODEC = "cut33_codec"
    const val BITRATE_KBPS = "cut33_bitrate_kbps"
}

/**
 * Convierte un PlayableItem del dominio en un MediaItem enriquecido de Media3.
 * Preserva todos los metadatos reales del corte o emisora para reconstrucción sin pérdida.
 */
@OptIn(UnstableApi::class)
fun PlayableItem.toMediaItem(): MediaItem {
    val extras = Bundle().apply {
        putString(MediaItemExtraKeys.ITEM_ID, id)
        putString(MediaItemExtraKeys.STREAM_URL, streamUrl)
        putString(MediaItemExtraKeys.ARTWORK_URL, artworkUrl)
        putString(MediaItemExtraKeys.STREAM_TYPE, type.name)
        durationMs?.let { putLong(MediaItemExtraKeys.DURATION_MS, it) }
        metadata.artistId?.let { putString(MediaItemExtraKeys.ARTIST_ID, it) }
        metadata.artistHandle?.let { putString(MediaItemExtraKeys.ARTIST_HANDLE, it) }
        metadata.genre?.let { putString(MediaItemExtraKeys.GENRE, it) }
        metadata.mood?.let { putString(MediaItemExtraKeys.MOOD, it) }
        if (metadata.tags.isNotEmpty()) {
            putStringArrayList(MediaItemExtraKeys.TAGS, ArrayList(metadata.tags))
        }
        metadata.releaseDate?.let { putString(MediaItemExtraKeys.RELEASE_DATE, it) }
        metadata.description?.let { putString(MediaItemExtraKeys.DESCRIPTION, it) }
        metadata.country?.let { putString(MediaItemExtraKeys.COUNTRY, it) }
        metadata.codec?.let { putString(MediaItemExtraKeys.CODEC, it) }
        metadata.bitrateKbps?.let { putInt(MediaItemExtraKeys.BITRATE_KBPS, it) }
    }

    val metadataBuilder = MediaMetadata.Builder()
        .setTitle(title)
        .setDisplayTitle(title)
        .setArtist(subtitle)
        .setSubtitle(subtitle)
        .setAlbumTitle(legalSourceName)
        .setIsPlayable(true)
        .setExtras(extras)

    metadata.genre?.let { metadataBuilder.setGenre(it) }
    metadata.description?.let { metadataBuilder.setDescription(it) }

    if (artworkUrl.isNotBlank()) {
        metadataBuilder.setArtworkUri(Uri.parse(artworkUrl))
    }

    val parsedUri = Uri.parse(streamUrl)
    val builder = MediaItem.Builder()
        .setMediaId(id)
        .setUri(parsedUri)
        .setRequestMetadata(
            MediaItem.RequestMetadata.Builder()
                .setMediaUri(parsedUri)
                .build()
        )
        .setMediaMetadata(metadataBuilder.build())

    // Solo cachear pistas on-demand en SimpleCache; jamás radios en vivo infinitas
    if (type == StreamType.ON_DEMAND_TRACK) {
        builder.setCustomCacheKey(id)
    } else {
        builder.setLiveConfiguration(MediaItem.LiveConfiguration.Builder().build())
    }

    return builder.build()
}

/**
 * Reconstruye un PlayableItem de dominio a partir del MediaItem activo en ExoPlayer.
 */
fun MediaItem.toPlayableItemOrNull(): PlayableItem? {
    val metadata = mediaMetadata
    val extras = metadata.extras

    val id = extras?.getString(MediaItemExtraKeys.ITEM_ID)
        ?.takeIf { it.isNotBlank() }
        ?: mediaId.takeIf { it.isNotBlank() }
        ?: return null

    val title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: return null
    val subtitle = metadata.artist?.toString().orEmpty()
    val streamUrl = extras?.getString(MediaItemExtraKeys.STREAM_URL)
        ?.takeIf { it.isNotBlank() }
        ?: localConfiguration?.uri?.toString()?.takeIf { it.isNotBlank() }
        ?: requestMetadata.mediaUri?.toString()?.takeIf { it.isNotBlank() }
        .orEmpty()

    if (streamUrl.isBlank()) return null

    val artworkUrl = extras?.getString(MediaItemExtraKeys.ARTWORK_URL)
        ?: metadata.artworkUri?.toString().orEmpty()

    val streamType = extras?.getString(MediaItemExtraKeys.STREAM_TYPE)
        ?.let { raw -> runCatching { StreamType.valueOf(raw) }.getOrNull() }
        ?: StreamType.ON_DEMAND_TRACK

    val durationMs = if (extras != null && extras.containsKey(MediaItemExtraKeys.DURATION_MS)) {
        extras.getLong(MediaItemExtraKeys.DURATION_MS).takeIf { it > 0L }
    } else {
        null
    }

    val itemMetadata = if (extras != null) {
        PlayableItemMetadata(
            artistId = extras.getString(MediaItemExtraKeys.ARTIST_ID),
            artistHandle = extras.getString(MediaItemExtraKeys.ARTIST_HANDLE),
            genre = extras.getString(MediaItemExtraKeys.GENRE),
            mood = extras.getString(MediaItemExtraKeys.MOOD),
            tags = extras.getStringArrayList(MediaItemExtraKeys.TAGS)?.toList().orEmpty(),
            releaseDate = extras.getString(MediaItemExtraKeys.RELEASE_DATE),
            description = extras.getString(MediaItemExtraKeys.DESCRIPTION),
            country = extras.getString(MediaItemExtraKeys.COUNTRY),
            codec = extras.getString(MediaItemExtraKeys.CODEC),
            bitrateKbps = if (extras.containsKey(MediaItemExtraKeys.BITRATE_KBPS)) {
                extras.getInt(MediaItemExtraKeys.BITRATE_KBPS).takeIf { it > 0 }
            } else {
                null
            }
        )
    } else {
        PlayableItemMetadata()
    }

    return PlayableItem(
        id = id,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = if (streamType == StreamType.LIVE_RADIO) null else durationMs,
        type = streamType,
        metadata = itemMetadata
    )
}
