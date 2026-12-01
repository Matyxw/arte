package com.sonorastream.app.presentation.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.presentation.components.PlayableArtwork
import com.sonorastream.app.presentation.theme.SonoraGreen
import com.sonorastream.app.presentation.theme.SonoraLiveRed
import com.sonorastream.app.presentation.theme.SonoraSurfaceElevated
import com.sonorastream.app.presentation.theme.SonoraTextPrimary
import com.sonorastream.app.presentation.theme.SonoraTextSecondary

/**
 * Mini-Player inferior persistente sobre la barra de navegación.
 * Al tocarlo despliega el FullPlayerSheet.
 */
@Composable
fun MiniPlayerBar(
    uiState: PlayerUiState,
    onExpandPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleFavorite: (PlayableItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val item = uiState.currentItem ?: return
    val playback = uiState.playback

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onExpandPlayer),
        color = SonoraSurfaceElevated,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayableArtwork(
                    artworkUrl = item.artworkUrl,
                    streamType = item.type,
                    size = 42.dp,
                    cornerRadius = 6.dp
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = SonoraTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.isLive) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(SonoraLiveRed)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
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

                IconButton(onClick = { onToggleFavorite(item) }) {
                    Icon(
                        imageVector = if (uiState.isCurrentFavorite) {
                            Icons.Rounded.Favorite
                        } else {
                            Icons.Rounded.FavoriteBorder
                        },
                        contentDescription = "Favorito",
                        tint = if (uiState.isCurrentFavorite) SonoraGreen else SonoraTextSecondary
                    )
                }

                IconButton(onClick = onTogglePlayPause) {
                    if (playback.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = SonoraGreen,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (playback.isPlaying) {
                                Icons.Rounded.Pause
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = if (playback.isPlaying) "Pausar" else "Reproducir",
                            tint = SonoraTextPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            // Indicador de progreso inferior adaptativo (barra lineal VOD vs franja Live)
            if (playback.isLiveStream) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(SonoraLiveRed, SonoraGreen, SonoraLiveRed)
                            )
                        )
                )
            } else {
                LinearProgressIndicator(
                    progress = { playback.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = SonoraGreen,
                    trackColor = Color.White.copy(alpha = 0.12f)
                )
            }
        }
    }
}
