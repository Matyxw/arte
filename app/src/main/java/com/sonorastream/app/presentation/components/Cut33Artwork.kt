package com.sonorastream.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.sonorastream.app.domain.model.StreamType
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.components.brand.Cut33Monogram
import com.sonorastream.app.presentation.components.brand.MonogramOpticalSize
import com.sonorastream.app.presentation.theme.Cut33Theme

/**
 * Portada Soberana CUT 33 (Ley I):
 * - Proporción estricta 1:1 y radio 0 dp absoluto (clip aplicado estrictamente después de sharedElement).
 * - Guarda perimetral de contraste de 0.5 dp (ink.primary al 8% oscuro / 10% claro).
 * - Cero botones, gradientes ni overlays invasivos sobre la imagen.
 * - Coil 3 con tamaño exacto en píxeles y crossfade de 150 ms sin saturar la memoria gráfica.
 */
@Composable
fun Cut33Artwork(
    artworkUrl: String,
    streamType: StreamType,
    size: Dp? = null,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    placeholderMemoryCacheKey: String? = null,
    maxDecodePx: Int = 560
) {
    val colors = Cut33Theme.colors
    val isRadio = streamType == StreamType.LIVE_RADIO
    val sizedModifier = if (size != null) {
        modifier.size(size)
    } else {
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    }
    val effectiveSize = size ?: 180.dp
    val density = LocalDensity.current
    val decodePx = if (size != null) {
        with(density) { size.roundToPx().coerceIn(48, maxDecodePx) }
    } else {
        maxDecodePx.coerceAtLeast(120)
    }

    Box(
        modifier = sizedModifier
            .clip(Cut33Theme.shapes.artwork)
            .background(colors.bgSurface1),
        contentAlignment = Alignment.Center
    ) {
        if (isRadio) {
            Icon(
                painter = painterResource(id = Cut33Icons.Radio),
                contentDescription = null,
                tint = colors.inkMuted,
                modifier = Modifier.size((effectiveSize * 0.36f).coerceAtLeast(18.dp))
            )
        } else {
            Cut33Monogram(
                size = (effectiveSize * 0.42f).coerceAtLeast(16.dp),
                opticalSize = if (effectiveSize >= 120.dp) MonogramOpticalSize.MASTER else MonogramOpticalSize.MICRO,
                monochrome = true,
                bodyColor = colors.inkMuted.copy(alpha = 0.45f)
            )
        }

        if (artworkUrl.isNotBlank()) {
            val context = LocalContext.current
            val request = remember(artworkUrl, decodePx, placeholderMemoryCacheKey, context) {
                ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .size(decodePx, decodePx)
                    .memoryCacheKey(artworkUrl)
                    .placeholderMemoryCacheKey(placeholderMemoryCacheKey ?: artworkUrl)
                    .crossfade(150)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Guarda perimetral obligatoria de 0.5 dp encima de la portada para discos monocromos
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(width = 0.5.dp, color = colors.artworkGuardBorder)
        )
    }
}
