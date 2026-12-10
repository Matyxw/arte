package com.sonorastream.app.presentation.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sonorastream.app.R
import com.sonorastream.app.presentation.theme.Cut33Theme

/**
 * Indicador técnico "EN VIVO" sobre chip arquitectónico de 4 dp.
 * Respeta Ley III (usa ink.primary / ink.secondary sobre bg.surface-2 para contraste AA en modo Papel).
 */
@Composable
fun LiveBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    animate: Boolean = false
) {
    val colors = Cut33Theme.colors
    val pulseAlpha = if (animate) {
        val infiniteTransition = rememberInfiniteTransition(label = "live_pulse")
        val animatedAlpha by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.28f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "live_indicator_alpha"
        )
        animatedAlpha
    } else {
        1f
    }

    val horizontalPadding = if (compact) 6.dp else 10.dp
    val verticalPadding = if (compact) 2.dp else 4.dp
    val indicatorSize = if (compact) 6.dp else 7.dp

    Row(
        modifier = modifier
            .clip(Cut33Theme.shapes.control)
            .background(colors.bgSurface2)
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(indicatorSize)
                .alpha(pulseAlpha)
                .background(colors.accentVermilion)
        )
        Text(
            text = stringResource(id = R.string.badge_live),
            style = Cut33Theme.typography.labelUI,
            color = colors.inkPrimary
        )
    }
}
