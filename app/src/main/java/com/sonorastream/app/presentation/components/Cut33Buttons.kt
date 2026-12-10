package com.sonorastream.app.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sonorastream.app.presentation.theme.Cut33Motion
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.rememberReducedMotion
import com.sonorastream.app.presentation.theme.shiftOklabLightness

/**
 * Matriz completa de estados interactivos de CUT 33 (v7.0 §5.3):
 * - Cero Ripple expansivo blanco.
 * - Pressed: escala mecánica 0.975 (SwitchDetent) + oscurecimiento perceptual -6% Oklab.
 * - Focused: anillo exterior nítido de 2 dp en border.strong con separación de 2 dp.
 * - Loading: pulso horizontal cálido sin spinner giratorio.
 */
@Composable
fun Cut33PrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val colors = Cut33Theme.colors
    val shapes = Cut33Theme.shapes
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.975f else 1f,
        animationSpec = Cut33Motion.switchDetentSpec(reducedMotion),
        label = "cta_scale"
    )

    val targetContainer = when {
        !enabled -> colors.bgSurface2
        isPressed -> colors.accentVermilion.shiftOklabLightness(-0.06f)
        else -> colors.accentVermilion
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(durationMillis = Cut33Motion.REDUCED_FADE_MS),
        label = "cta_bg"
    )

    val contentColor = if (enabled) colors.inkOnAccent else colors.inkOnSurface2
    val focusRingColor = colors.borderStrong

    val pulseTransition = rememberInfiniteTransition(label = "cta_loading")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cta_loading_alpha"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = Cut33Theme.spacing.minTouchTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                if (isFocused) {
                    val gap = 2.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val radius = 6.dp.toPx()
                    drawRoundRect(
                        color = focusRingColor,
                        topLeft = Offset(-gap, -gap),
                        size = Size(size.width + gap * 2, size.height + gap * 2),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = stroke)
                    )
                }
            }
            .clip(shapes.control)
            .background(containerColor)
            .drawBehind {
                if (isLoading) {
                    drawRect(color = colors.inkOnAccent.copy(alpha = pulseAlpha))
                }
            }
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides contentColor
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
fun Cut33StudioButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    content: @Composable RowScope.() -> Unit
) {
    val colors = Cut33Theme.colors
    val shapes = Cut33Theme.shapes
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.975f else 1f,
        animationSpec = Cut33Motion.switchDetentSpec(reducedMotion),
        label = "studio_btn_scale"
    )

    val targetContainer = when {
        !enabled -> colors.bgSurface2
        isPressed -> colors.inkPrimary.shiftOklabLightness(-0.06f)
        else -> colors.inkPrimary
    }
    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(durationMillis = Cut33Motion.REDUCED_FADE_MS),
        label = "studio_btn_bg"
    )

    val contentColor = if (enabled) colors.bgCanvas else colors.inkOnSurface2
    val focusRingColor = colors.borderStrong

    val pulseTransition = rememberInfiniteTransition(label = "studio_btn_loading")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700),
            repeatMode = RepeatMode.Reverse
        ),
        label = "studio_btn_loading_alpha"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = Cut33Theme.spacing.minTouchTarget)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                if (isFocused) {
                    val gap = 2.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val radius = 6.dp.toPx()
                    drawRoundRect(
                        color = focusRingColor,
                        topLeft = Offset(-gap, -gap),
                        size = Size(size.width + gap * 2, size.height + gap * 2),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = stroke)
                    )
                }
            }
            .clip(shapes.control)
            .background(containerColor)
            .drawBehind {
                if (isLoading) {
                    drawRect(color = colors.bgCanvas.copy(alpha = pulseAlpha))
                }
            }
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .clickable(
                enabled = enabled && !isLoading,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides contentColor
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
fun Cut33FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes iconRes: Int? = null
) {
    val colors = Cut33Theme.colors
    val shapes = Cut33Theme.shapes
    val reducedMotion = rememberReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.975f else 1f,
        animationSpec = Cut33Motion.tabSnapSpec(reducedMotion),
        label = "chip_scale"
    )

    val bgColor by animateColorAsState(
        targetValue = when {
            selected && isPressed -> colors.inkPrimary.shiftOklabLightness(-0.06f)
            selected -> colors.inkPrimary
            isPressed -> colors.bgSurface2
            else -> colors.bgSurface1
        },
        animationSpec = tween(durationMillis = Cut33Motion.REDUCED_FADE_MS),
        label = "chip_bg"
    )

    val inkColor = if (selected) colors.bgCanvas else colors.inkSecondary
    val focusRingColor = colors.borderStrong

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                if (isFocused) {
                    val gap = 2.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val radius = 6.dp.toPx()
                    drawRoundRect(
                        color = focusRingColor,
                        topLeft = Offset(-gap, -gap),
                        size = Size(size.width + gap * 2, size.height + gap * 2),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = stroke)
                    )
                }
            }
            .clip(shapes.control)
            .background(bgColor)
            .focusable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (iconRes != null) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = inkColor,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(16.dp)
            )
        }
        Text(
            text = label,
            style = Cut33Theme.typography.trackTitle,
            color = inkColor,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

@Composable
fun Cut33IconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    containerColor: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    val colors = Cut33Theme.colors
    val shapes = Cut33Theme.shapes
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg by animateColorAsState(
        targetValue = when {
            isPressed && enabled -> colors.bgSurface2
            else -> containerColor
        },
        animationSpec = tween(durationMillis = 120),
        label = "icon_btn_bg"
    )
    val focusRingColor = colors.borderStrong

    Box(
        modifier = modifier
            .size(size.coerceAtLeast(Cut33Theme.spacing.minTouchTarget))
            .drawBehind {
                if (isFocused) {
                    val gap = 2.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val radius = 6.dp.toPx()
                    drawRoundRect(
                        color = focusRingColor,
                        topLeft = Offset(-gap, -gap),
                        size = Size(this.size.width + gap * 2, this.size.height + gap * 2),
                        cornerRadius = CornerRadius(radius, radius),
                        style = Stroke(width = stroke)
                    )
                }
            }
            .clip(shapes.control)
            .background(bg)
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
