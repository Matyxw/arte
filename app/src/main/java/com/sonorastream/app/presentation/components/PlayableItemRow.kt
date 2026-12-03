package com.sonorastream.app.presentation.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.haptics.Cut33HapticEvent
import com.sonorastream.app.presentation.haptics.rememberCut33Haptics
import com.sonorastream.app.presentation.theme.Cut33Motion
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.rememberReducedMotion
import java.util.Locale

/**
 * Formatea una duración en milisegundos al formato legible mm:ss (o h:mm:ss).
 */
fun formatDurationMs(durationMs: Long?): String {
    if (durationMs == null || durationMs <= 0L) return "00:00"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Fila editorial de pista / emisora conforme a CUT 33 v7.0:
 * - Tocar el cuerpo de la fila abre el Detalle de Obra/Emisora.
 * - Botón dedicado Play (>= 48 dp) reproduce al instante con háptica mecánica L1/L2/L3.
 * - Botón ••• (>= 48 dp) abre la Hoja de Acciones (Play Next, Añadir al final, Estante, Ficha, Señal).
 * - Portada soberana 1:1 (0 dp, guarda 0.5 dp, cero overlays encima).
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PlayableItemRow(
    item: PlayableItem,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onOpenDetail: () -> Unit,
    onPlayNow: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    sharedTransitionScope: SharedTransitionScope? = null,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    sharedArtworkKey: String? = null
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val reducedMotion = rememberReducedMotion()
    val haptics = rememberCut33Haptics()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val rowBackground by animateColorAsState(
        targetValue = when {
            isPressed -> colors.bgSurface2
            isActive -> colors.bgSurface1
            else -> Color.Transparent
        },
        animationSpec = tween(durationMillis = Cut33Motion.REDUCED_FADE_MS),
        label = "row_bg"
    )
    val focusRingColor = colors.borderStrong

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = spacing.trackRowMinHeight)
                .background(rowBackground)
                .drawBehind {
                    if (isActive) {
                        val barWidth = 2.dp.toPx()
                        val barX = if (layoutDirection == LayoutDirection.Rtl) size.width - barWidth else 0f
                        drawRect(
                            color = colors.accentVermilion,
                            topLeft = Offset(barX, 0f),
                            size = Size(barWidth, size.height)
                        )
                    }
                    if (isFocused) {
                        val stroke = 2.dp.toPx()
                        drawRect(
                            color = focusRingColor,
                            topLeft = Offset(stroke / 2f, stroke / 2f),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke)
                        )
                    }
                }
                .focusable(interactionSource = interactionSource)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onOpenDetail
                )
                .testTag("playable_row_${item.id}")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = spacing.screenHorizontal,
                        end = 10.dp,
                        top = 10.dp,
                        bottom = 10.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Cut33Artwork(
                    artworkUrl = item.artworkUrl,
                    streamType = item.type,
                    size = 52.dp,
                    contentDescription = item.title,
                    placeholderMemoryCacheKey = item.artworkUrl,
                    modifier = Modifier.cut33SharedElement(
                        key = sharedArtworkKey,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        reducedMotion = reducedMotion
                    )
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.title,
                        style = Cut33Theme.typography.trackTitle,
                        color = if (isActive) colors.accentVermilionTx else colors.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (item.isLive) {
                            LiveBadge(compact = true)
                        } else {
                            Text(
                                text = formatDurationMs(item.durationMs),
                                style = Cut33Theme.typography.archiveMono,
                                color = colors.inkMuted
                            )
                        }

                        if (isFavorite) {
                            Icon(
                                painter = painterResource(id = Cut33Icons.ShelfSaved),
                                contentDescription = null,
                                tint = colors.accentVermilion,
                                modifier = Modifier.size(12.dp)
                            )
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

                Spacer(modifier = Modifier.width(4.dp))

                Cut33IconButton(
                    onClick = {
                        haptics.perform(Cut33HapticEvent.PLAY_PAUSE)
                        onPlayNow()
                    },
                    modifier = Modifier.testTag("row_play_${item.id}")
                ) {
                    Icon(
                        painter = painterResource(
                            id = if (isActive && isPlaying) Cut33Icons.Pause else Cut33Icons.Play
                        ),
                        contentDescription = stringResource(id = R.string.row_play_now_desc, item.title),
                        tint = if (isActive) colors.accentVermilion else colors.inkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Cut33IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.testTag("row_more_${item.id}")
                ) {
                    Icon(
                        painter = painterResource(id = Cut33Icons.More),
                        contentDescription = stringResource(id = R.string.row_more_actions_desc, item.title),
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = colors.borderSubtle,
            modifier = Modifier.padding(horizontal = spacing.screenHorizontal)
        )
    }
}
