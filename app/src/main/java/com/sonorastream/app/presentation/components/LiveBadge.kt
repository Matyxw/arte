package com.sonorastream.app.presentation.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.sonorastream.app.presentation.theme.SonoraLiveRed
import com.sonorastream.app.presentation.theme.SonoraTextPrimary

/**
 * Indicador animado "● EN VIVO" renderizado exclusivamente para streams
 * continuos (StreamType.LIVE_RADIO) en lugar de una barra de progreso finita.
 */
@Composable
fun LiveBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )

    val horizontalPadding = if (compact) 6.dp else 10.dp
    val verticalPadding = if (compact) 2.dp else 5.dp
    val dotSize = if (compact) 6.dp else 8.dp

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(SonoraLiveRed.copy(alpha = 0.18f))
            .border(
                width = 1.dp,
                color = SonoraLiveRed.copy(alpha = 0.5f),
                shape = RoundedCornerShape(50)
            )
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(dotSize)
                .alpha(pulseAlpha)
                .clip(CircleShape)
                .background(SonoraLiveRed)
        )
        Text(
            text = "EN VIVO",
            style = if (compact) {
                MaterialTheme.typography.labelSmall
            } else {
                MaterialTheme.typography.labelMedium
            },
            color = SonoraTextPrimary
        )
    }
}
