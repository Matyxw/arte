package com.sonorastream.app.presentation.atmosphere

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import com.sonorastream.app.presentation.theme.Cut33Motion
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.rememberReducedMotion
import kotlin.math.max

/**
 * Superficie atmosférica de 3 capas (CUT 33 v7.0 §3.4):
 * 1. Lienzo base bg.canvas edge-to-edge.
 * 2. Halo radial asimétrico suave detrás del cuadrante superior de la portada (crossfade 650 ms).
 * 3. Micro-grano monocromo cacheado al 2.5% en El Escenario para evitar banding OLED.
 */
@Composable
fun AmbientBleedAtmosphere(
    itemId: String,
    artworkUrl: String,
    ambientBleedEngine: AmbientBleedEngine,
    modifier: Modifier = Modifier,
    ambientBleedEnabled: Boolean = true,
    showMicroGrain: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = Cut33Theme.colors
    val reducedMotion = rememberReducedMotion()

    var extractedPalette by remember(itemId, artworkUrl) {
        mutableStateOf<AmbientBleedColors?>(null)
    }
    var grainTile by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(itemId, artworkUrl, ambientBleedEnabled) {
        if (ambientBleedEnabled) {
            extractedPalette = ambientBleedEngine.extractPalette(
                itemId = itemId,
                artworkUrl = artworkUrl
            )
        }
    }

    LaunchedEffect(showMicroGrain) {
        if (showMicroGrain && grainTile == null) {
            grainTile = ambientBleedEngine.getMicroGrainTile()
        }
    }

    val targetHalo = extractedPalette?.let { palette ->
        if (colors.isDark) palette.darkHalo else palette.lightHalo
    } ?: colors.bgSurface1

    val animatedHalo by animateColorAsState(
        targetValue = targetHalo,
        animationSpec = Cut33Motion.ambientFadeSpec(reducedMotion),
        label = "ambient_bleed_halo"
    )

    val grainBrush = remember(grainTile) {
        grainTile?.let { tile ->
            ShaderBrush(
                ImageShader(
                    image = tile,
                    tileModeX = TileMode.Repeated,
                    tileModeY = TileMode.Repeated
                )
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bgCanvas)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val haloBrush = if (ambientBleedEnabled) {
                        val center = Offset(
                            x = size.width * 0.44f,
                            y = size.height * 0.25f
                        )
                        val radius = max(size.width, size.height) * 0.78f
                        Brush.radialGradient(
                            0.0f to animatedHalo.copy(alpha = 0.96f),
                            0.48f to animatedHalo.copy(alpha = 0.48f),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = radius
                        )
                    } else {
                        null
                    }
                    onDrawBehind {
                        if (haloBrush != null) {
                            drawRect(brush = haloBrush)
                        }
                        if (showMicroGrain && grainBrush != null) {
                            drawRect(
                                brush = grainBrush,
                                alpha = 0.025f
                            )
                        }
                    }
                }
        )

        content()
    }
}
