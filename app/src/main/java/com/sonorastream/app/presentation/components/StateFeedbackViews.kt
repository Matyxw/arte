package com.sonorastream.app.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sonorastream.app.R
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.theme.Cut33Theme

/**
 * Esqueleto tonal cálido respirando entre bg.surface-1 y bg.surface-2 (v7.0 §5.3).
 * Cero spinners giratorios. Portadas 0 dp, líneas 4 dp.
 */
@Composable
fun LoadingListPlaceholder(
    modifier: Modifier = Modifier,
    itemCount: Int = 8
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val transition = rememberInfiniteTransition(label = "warm_skeleton")
    val surfacePulse by transition.animateColor(
        initialValue = colors.bgSurface1,
        targetValue = colors.bgSurface2,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "warm_skeleton_color"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.screenHorizontal, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        repeat(itemCount) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(surfacePulse)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(14.dp)
                            .clip(Cut33Theme.shapes.control)
                            .background(surfacePulse)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.45f)
                            .height(11.dp)
                            .clip(Cut33Theme.shapes.control)
                            .background(surfacePulse)
                    )
                }
            }
        }
    }
}

/**
 * Vista editorial de señal interrumpida con acción directa de reintento.
 */
@Composable
fun ErrorRetryView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.xl, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(Cut33Theme.shapes.control)
                .background(colors.bgSurface1),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = Cut33Icons.SignalPath),
                contentDescription = null,
                tint = colors.semanticWarning,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(id = R.string.offline_title),
            style = Cut33Theme.typography.sectionTitle,
            color = colors.inkPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = message.ifBlank { stringResource(id = R.string.offline_body) },
            style = Cut33Theme.typography.bodyUI,
            color = colors.inkSecondary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        Cut33StudioButton(
            onClick = onRetry,
            modifier = Modifier.testTag("error_retry_button")
        ) {
            Text(
                text = stringResource(id = R.string.action_retry),
                style = Cut33Theme.typography.trackTitle
            )
        }
    }
}

/**
 * Estado vacío editorial con voz calma (CUT 33 v7.0 §6.2).
 */
@Composable
fun EmptyStateView(
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xl, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(Cut33Theme.shapes.control)
                .background(colors.bgSurface1),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = colors.inkSecondary,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = title,
            style = Cut33Theme.typography.sectionTitle,
            color = colors.inkPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = description,
            style = Cut33Theme.typography.bodyUI,
            color = colors.inkSecondary,
            textAlign = TextAlign.Center
        )
    }
}
