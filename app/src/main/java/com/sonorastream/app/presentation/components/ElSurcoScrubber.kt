package com.sonorastream.app.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sonorastream.app.R
import com.sonorastream.app.presentation.haptics.Cut33HapticEvent
import com.sonorastream.app.presentation.haptics.rememberCut33Haptics
import com.sonorastream.app.presentation.theme.Cut33Motion
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.rememberReducedMotion
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Scrubber Propietario "El Surco" (CUT 33 v7.0 §5.1):
 * - En reposo: riel fino de 2 dp + cabezal afilado vertical de 2.5 x 14 dp en Lathe Vermilion.
 * - Área táctil invisible obligatoria >= 48 dp de alto a todo lo ancho.
 * - Al arrastrar: expansión a 6 dp (FaderScrub spring) + píldora flotante anti-oclusión
 *   elevada por encima del pulgar con tiempo exacto en IBM Plex Mono + ticks hápticos L1/L2 (silencio en L3).
 * - Estado buffering: pulso cálido translúcido recorriendo el riel (cero spinner).
 * - Modo opcional Seekprint: micro-forma de onda de baja altura.
 */
@Composable
fun ElSurcoScrubber(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    isBuffering: Boolean = false,
    seekprintEnabled: Boolean = false,
    seedKey: String = ""
) {
    val colors = Cut33Theme.colors
    val reducedMotion = rememberReducedMotion()
    val haptics = rememberCut33Haptics()
    val safeDuration = durationMs.coerceAtLeast(1L)
    var isDragging by remember(seedKey) { mutableStateOf(false) }
    var dragFraction by remember(seedKey) { mutableFloatStateOf(0f) }
    var lastHapticBucket by remember(seedKey) { mutableIntStateOf(-1) }
    var trackWidthPx by remember { mutableIntStateOf(1) }
    var pillWidthPx by remember { mutableIntStateOf(0) }

    val playbackFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val activeFraction = if (isDragging) dragFraction else playbackFraction
    val displayedMs = if (isDragging) (dragFraction * safeDuration).toLong() else positionMs

    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 6.dp else 2.dp,
        animationSpec = Cut33Motion.faderScrubSpec(reducedMotion),
        label = "surco_track_height"
    )

    val bufferSweep = if (isBuffering) {
        val bufferTransition = rememberInfiniteTransition(label = "surco_buffering")
        val animatedSweep by bufferTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100),
                repeatMode = RepeatMode.Restart
            ),
            label = "surco_buffer_sweep"
        )
        animatedSweep
    } else {
        0f
    }

    val seekprintAmplitudes = remember(seedKey) {
        val hash = seedKey.hashCode()
        List(44) { idx ->
            val mixed = abs((hash * 31 + idx * 17) xor (idx * 97)) % 100
            0.22f + (mixed / 100f) * 0.78f
        }
    }

    val seekSemanticsLabel = stringResource(id = R.string.scrubber_seek_label)
    val density = LocalDensity.current
    val pillOffsetY = with(density) { (-44).dp.roundToPx() }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .onSizeChanged { trackWidthPx = it.width.coerceAtLeast(1) }
            .focusable()
            .semantics {
                contentDescription = seekSemanticsLabel
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = activeFraction,
                    range = 0f..1f
                )
                setProgress { targetFraction ->
                    val clamped = targetFraction.coerceIn(0f, 1f)
                    onSeekTo((clamped * safeDuration).toLong())
                    true
                }
            }
            .pointerInput(safeDuration) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    haptics.perform(Cut33HapticEvent.SCRUB_TICK)
                    onSeekTo((fraction * safeDuration).toLong())
                }
            }
            .pointerInput(safeDuration) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        isDragging = true
                        val initialFraction = (startOffset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        dragFraction = initialFraction
                        lastHapticBucket = (initialFraction * 20).toInt()
                        haptics.perform(Cut33HapticEvent.SCRUB_TICK)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val next = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        dragFraction = next
                        val bucket = (next * 20).toInt()
                        if (bucket != lastHapticBucket) {
                            lastHapticBucket = bucket
                            haptics.perform(Cut33HapticEvent.SCRUB_TICK)
                        }
                    },
                    onDragEnd = {
                        val targetMs = (dragFraction * safeDuration).toLong()
                        isDragging = false
                        haptics.perform(Cut33HapticEvent.SCRUB_TICK)
                        onSeekTo(targetMs)
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Píldora flotante anti-oclusión elevada sobre el pulgar al arrastrar
        AnimatedVisibility(
            visible = isDragging,
            enter = fadeIn(tween(100)),
            exit = fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    val centerPx = (activeFraction * trackWidthPx).roundToInt()
                    val clampedX = (centerPx - pillWidthPx / 2)
                        .coerceIn(0, (trackWidthPx - pillWidthPx).coerceAtLeast(0))
                    IntOffset(x = clampedX, y = pillOffsetY)
                }
        ) {
            Box(
                modifier = Modifier
                    .onSizeChanged { pillWidthPx = it.width }
                    .clip(Cut33Theme.shapes.control)
                    .background(colors.bgElevated)
                    .border(width = 1.dp, color = colors.borderStrong, shape = Cut33Theme.shapes.control)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = formatDurationMs(displayedMs),
                    style = Cut33Theme.typography.archiveMono,
                    color = colors.inkPrimary
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
        ) {
            val cy = size.height / 2f
            val hPx = trackHeight.toPx()
            val topY = cy - hPx / 2f
            val activeW = size.width * activeFraction

            if (seekprintEnabled) {
                val barCount = seekprintAmplitudes.size
                val slotW = size.width / barCount.toFloat()
                val barW = (slotW * 0.56f).coerceAtLeast(1.5.dp.toPx())
                val maxBarH = if (isDragging) 18.dp.toPx() else 12.dp.toPx()
                seekprintAmplitudes.forEachIndexed { i, amp ->
                    val bx = i * slotW + (slotW - barW) / 2f
                    val bh = (maxBarH * amp).coerceAtLeast(hPx)
                    val isPlayedBar = bx <= activeW
                    drawRect(
                        color = if (isPlayedBar) colors.accentVermilion else colors.borderStrong,
                        topLeft = Offset(bx, cy - bh / 2f),
                        size = Size(barW, bh)
                    )
                }
            } else {
                // Riel sin reproducir
                drawRect(
                    color = colors.borderStrong,
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, hPx)
                )

                // Pulso cálido de buffering sin spinner
                if (isBuffering) {
                    val pulseW = size.width * 0.28f
                    val pulseX = -pulseW + (size.width + pulseW) * bufferSweep
                    val startX = pulseX.coerceIn(0f, size.width)
                    val endX = (pulseX + pulseW).coerceIn(0f, size.width)
                    if (endX > startX) {
                        drawRect(
                            color = colors.accentVermilion.copy(alpha = 0.35f),
                            topLeft = Offset(startX, topY),
                            size = Size(endX - startX, hPx)
                        )
                    }
                }

                // Riel reproducido en Lathe Vermilion
                if (activeW > 0f) {
                    drawRect(
                        color = colors.accentVermilion,
                        topLeft = Offset(0f, topY),
                        size = Size(activeW, hPx)
                    )
                }
            }

            // Cabezal vertical afilado 2.5 x 14 dp (o 18 dp al arrastrar)
            val thumbW = 2.5.dp.toPx()
            val thumbH = if (isDragging) 18.dp.toPx() else 14.dp.toPx()
            val thumbX = (activeW - thumbW / 2f).coerceIn(0f, (size.width - thumbW).coerceAtLeast(0f))
            drawRect(
                color = colors.accentVermilion,
                topLeft = Offset(thumbX, cy - thumbH / 2f),
                size = Size(thumbW, thumbH)
            )
        }
    }
    }
}
