package com.sonorastream.app.presentation.player

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.media.PlaybackProgress
import com.sonorastream.app.presentation.components.Cut33Artwork
import com.sonorastream.app.presentation.components.Cut33IconButton
import com.sonorastream.app.presentation.components.Cut33SharedKeys
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.components.cut33SharedElement
import com.sonorastream.app.presentation.components.cut33SharedTitleBounds
import com.sonorastream.app.presentation.haptics.Cut33HapticEvent
import com.sonorastream.app.presentation.haptics.rememberCut33Haptics
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.rememberReducedMotion
import kotlinx.coroutines.flow.StateFlow

/**
 * Mini-Reproductor acoplado sobre la barra de navegación (CUT 33 v7.0 §8):
 * - Fondo bg.elevated, tonalElevation = 0 dp, sin bordes redondeados.
 * - Línea bermellón superior de 2 dp indicando progreso / transmisión en vivo.
 * - Portada 44 x 44 dp a 0 dp + guarda 0.5 dp enlazada por SharedTransitionLayout con El Escenario.
 * - Botón Play/Pausa >= 48 x 48 dp con háptica física y gesto horizontal sobre título para pasar de corte.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MiniPlayerBar(
    uiState: PlayerUiState,
    playbackProgressFlow: StateFlow<PlaybackProgress>,
    onExpandPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleFavorite: (PlayableItem) -> Unit,
    onSkipToNext: () -> Unit = {},
    onSkipToPrevious: () -> Unit = {},
    onClearError: () -> Unit = {},
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null
) {
    val item = uiState.currentItem ?: return
    val playback = uiState.playback
    val colors = Cut33Theme.colors
    val reducedMotion = rememberReducedMotion()
    val haptics = rememberCut33Haptics()

    var swipeDelta by remember(item.id) { mutableFloatStateOf(0f) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onExpandPlayer
            )
            .testTag("mini_player_bar"),
        color = colors.bgElevated,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MiniProgressStrip(
                progressFlow = playbackProgressFlow,
                isLiveStream = playback.isLiveStream,
                isBuffering = playback.isBuffering,
                accentColor = colors.accentVermilion,
                borderColor = colors.borderSubtle
            )

            playback.playbackError?.takeIf { it.isNotBlank() }?.let { errorMsg ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.bgSurface1)
                        .padding(start = Cut33Theme.spacing.screenHorizontal, end = 6.dp, top = 4.dp, bottom = 4.dp)
                        .testTag("mini_player_error_banner"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.SignalPath),
                        contentDescription = null,
                        tint = colors.semanticDanger,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = errorMsg,
                        style = Cut33Theme.typography.bodyUI,
                        color = colors.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Cut33IconButton(
                        onClick = onClearError,
                        modifier = Modifier.testTag("mini_player_error_dismiss")
                    ) {
                        Icon(
                            painter = painterResource(id = Cut33Icons.Close),
                            contentDescription = stringResource(id = R.string.error_dismiss),
                            tint = colors.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Cut33Theme.spacing.screenHorizontal, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Cut33Artwork(
                    artworkUrl = item.artworkUrl,
                    streamType = item.type,
                    size = 44.dp,
                    contentDescription = item.title,
                    placeholderMemoryCacheKey = item.artworkUrl,
                    modifier = Modifier.cut33SharedElement(
                        key = Cut33SharedKeys.miniStageArtwork(item.id),
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        reducedMotion = reducedMotion
                    )
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(item.id) {
                            detectHorizontalDragGestures(
                                onDragStart = { swipeDelta = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    swipeDelta += dragAmount
                                },
                                onDragEnd = {
                                    when {
                                        swipeDelta < -90f -> {
                                            haptics.perform(Cut33HapticEvent.SIDE_FLIP_THUD)
                                            onSkipToNext()
                                        }
                                        swipeDelta > 90f -> {
                                            haptics.perform(Cut33HapticEvent.SIDE_FLIP_THUD)
                                            onSkipToPrevious()
                                        }
                                    }
                                    swipeDelta = 0f
                                }
                            )
                        }
                ) {
                    Text(
                        text = item.title,
                        style = Cut33Theme.typography.trackTitle,
                        color = colors.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.cut33SharedTitleBounds(
                            key = Cut33SharedKeys.miniStageTitle(item.id),
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            reducedMotion = reducedMotion
                        )
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.isLive) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(colors.accentVermilion)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = item.subtitle,
                            style = Cut33Theme.typography.bodyUI,
                            color = colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Cut33IconButton(
                    onClick = {
                        haptics.perform(Cut33HapticEvent.SAVE_SHELF)
                        onToggleFavorite(item)
                    },
                    modifier = Modifier.testTag("mini_player_shelf_button")
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (uiState.isCurrentFavorite) Cut33Icons.ShelfSaved else Cut33Icons.Shelf
                        ),
                        contentDescription = stringResource(
                            id = if (uiState.isCurrentFavorite) R.string.shelf_remove else R.string.shelf_save
                        ),
                        tint = if (uiState.isCurrentFavorite) colors.accentVermilion else colors.inkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                val showPause = playback.isActivelyPlayingOrBuffering
                Cut33IconButton(
                    onClick = {
                        haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                        onTogglePlayPause()
                    },
                    modifier = Modifier.testTag("mini_player_play_pause_button")
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (showPause) Cut33Icons.Pause else Cut33Icons.Play
                        ),
                        contentDescription = stringResource(
                            id = if (showPause) R.string.action_pause else R.string.action_play
                        ),
                        tint = if (playback.isBuffering) colors.accentVermilion else colors.inkPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniProgressStrip(
    progressFlow: StateFlow<PlaybackProgress>,
    isLiveStream: Boolean,
    isBuffering: Boolean,
    accentColor: Color,
    borderColor: Color
) {
    val progress by progressFlow.collectAsStateWithLifecycle()
    val barColor = if (isBuffering) {
        val bufferTransition = rememberInfiniteTransition(label = "mini_buffer")
        val bufferAlpha by bufferTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 0.95f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700),
                repeatMode = RepeatMode.Reverse
            ),
            label = "mini_buffer_alpha"
        )
        accentColor.copy(alpha = bufferAlpha)
    } else {
        accentColor
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(borderColor)
        ) {
            val fraction = if (isLiveStream) 1f else progress.progressFraction.coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(2.dp)
                    .background(barColor)
            )
        }
    }
}
