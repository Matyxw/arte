package com.sonorastream.app.media

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType

/**
 * Claves de extras embebidos en MediaMetadata para reconstruir sin pérdida
 * el modelo de dominio PlayableItem desde MediaSession/MediaController
 * (incluso si la UI se recrea mientras el Foreground Service sigue activo).
 */
private object MediaItemExtraKeys {
    const val ITEM_ID = "sonora_item_id"
    const val STREAM_URL = "sonora_stream_url"
    const val ARTWORK_URL = "sonora_artwork_url"
    const val DURATION_MS = "sonora_duration_ms"
    const val STREAM_TYPE = "sonora_stream_type"
}

/**
 * Convierte un PlayableItem del dominio en un MediaItem enriquecido de Media3.
 * Los metadatos cargados aquí alimentan automáticamente la notificación del sistema,
 * la pantalla de bloqueo, controles Bluetooth y Android Auto.
 */
fun PlayableItem.toMediaItem(): MediaItem {
    val extras = Bundle().apply {
        putString(MediaItemExtraKeys.ITEM_ID, id)
        putString(MediaItemExtraKeys.STREAM_URL, streamUrl)
        putString(MediaItemExtraKeys.ARTWORK_URL, artworkUrl)
        putString(MediaItemExtraKeys.STREAM_TYPE, type.name)
        durationMs?.let { putLong(MediaItemExtraKeys.DURATION_MS, it) }
    }

    val metadataBuilder = MediaMetadata.Builder()
        .setTitle(title)
        .setDisplayTitle(title)
        .setArtist(subtitle)
        .setSubtitle(subtitle)
        .setAlbumTitle(legalSourceName)
        .setIsPlayable(true)
        .setExtras(extras)

    if (artworkUrl.isNotBlank()) {
        metadataBuilder.setArtworkUri(Uri.parse(artworkUrl))
    }

    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(Uri.parse(streamUrl))
        .setMediaMetadata(metadataBuilder.build())
        .build()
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
        ?: localConfiguration?.uri?.toString().orEmpty()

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

    return PlayableItem(
        id = id,
        title = title,
        subtitle = subtitle,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        durationMs = if (streamType == StreamType.LIVE_RADIO) null else durationMs,
        type = streamType
    )
}
