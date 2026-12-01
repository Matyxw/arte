package com.sonorastream.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.presentation.theme.SonoraGreen
import com.sonorastream.app.presentation.theme.SonoraGreenDark
import com.sonorastream.app.presentation.theme.SonoraSurfaceElevated
import com.sonorastream.app.presentation.theme.SonoraSurfaceHighlight
import com.sonorastream.app.presentation.theme.SonoraTextPrimary
import com.sonorastream.app.presentation.theme.SonoraTextSecondary
import java.util.Locale

/**
 * Formatea una duración en milisegundos al formato legible mm:ss (o h:mm:ss).
 */
fun formatDurationMs(durationMs: Long?): String {
    if (durationMs == null || durationMs <= 0L) return "0:00"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

/**
 * Portada asíncrona con caché mediante Coil y fallback vectorial según StreamType.
 */
@Composable
fun PlayableArtwork(
    artworkUrl: String,
    streamType: StreamType,
    size: Dp,
    cornerRadius: Dp = 8.dp,
    isActive: Boolean = false,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isRadio = streamType == StreamType.LIVE_RADIO
    val fallbackBrush = if (isRadio) {
        Brush.linearGradient(listOf(SonoraSurfaceElevated, SonoraGreenDark.copy(alpha = 0.55f)))
    } else {
        Brush.linearGradient(listOf(SonoraSurfaceHighlight, SonoraSurfaceElevated))
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(fallbackBrush),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isRadio) Icons.Rounded.Radio else Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = if (isRadio) SonoraGreen.copy(alpha = 0.85f) else SonoraTextSecondary,
            modifier = Modifier.size(size * 0.44f)
        )

        if (artworkUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(artworkUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (isActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Pause,
                    contentDescription = null,
                    tint = SonoraGreen,
                    modifier = Modifier.size(size * 0.45f)
                )
            }
        }
    }
}

/**
 * Fila reutilizable estilo Spotify para cualquier PlayableItem (track VOD o radio en vivo).
 */
@Composable
fun PlayableItemRow(
    item: PlayableItem,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rowBackground = if (isActive) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(rowBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayableArtwork(
            artworkUrl = item.artworkUrl,
            streamType = item.type,
            size = 52.dp,
            cornerRadius = 8.dp,
            isActive = isActive,
            isPlaying = isPlaying
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isActive) SonoraGreen else SonoraTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (item.isLive) {
                    LiveBadge(compact = true)
                } else {
                    Text(
                        text = formatDurationMs(item.durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = SonoraTextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }

                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SonoraTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = if (isFavorite) "Quitar de Me Gusta" else "Agregar a Me Gusta",
                tint = if (isFavorite) SonoraGreen else SonoraTextSecondary
            )
        }
    }
}
