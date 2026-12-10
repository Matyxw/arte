package com.sonorastream.app.presentation.components.brand

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sonorastream.app.R
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.InstrumentSansFontFamily

enum class MonogramOpticalSize {
    /** >= 48 dp: ángulo exacto 33.00°, kerf k = 1.40u, desplazamiento +0.45u */
    MASTER,
    /** 20–47 dp y <monochrome> 60 dp: pendiente 3:2, kerf k = 1.75u */
    COMPACT,
    /** 16–19 dp y ic_stat_cut33: pendiente 3:2, kerf k = 2.00u, contraformas abiertas */
    MICRO
}

private data class MonogramPaths(
    val bodyPathData: String,
    val piecePathData: String
)

object Cut33MonogramVectorData {
    const val MASTER_BODY_PATH_DATA = "M1.55,2.85L6.31,2.85L7.04,2.90L7.75,3.06L8.43,3.32L9.06,3.68L9.64,4.12L10.15,4.65L10.57,5.24L10.90,5.89L11.14,6.58L11.27,7.29L11.30,8.02L11.22,8.74L11.03,9.45L10.75,10.12L10.37,10.74L9.90,11.30L9.33,11.45L9.58,11.60L10.13,12.21L10.59,12.90L10.94,13.64L11.17,14.43L11.29,15.25L11.28,16.07L11.15,16.88L10.90,17.67L10.54,18.41L10.08,19.09L9.51,19.69L8.87,20.20L8.15,20.61L7.39,20.91L6.58,21.09L5.76,21.15L1.40,21.15L1.40,18.40L5.76,18.40L6.38,18.33L6.97,18.12L7.50,17.79L7.94,17.35L8.27,16.82L8.48,16.23L8.55,15.61L8.48,14.99L8.27,14.40L7.94,13.88L7.50,13.43L6.97,13.10L6.38,12.90L4.33,12.83L4.33,10.08L6.31,10.08L6.81,10.02L7.28,9.85L7.71,9.59L8.06,9.23L8.33,8.81L8.49,8.34L8.55,7.84L8.49,7.34L8.33,6.87L8.06,6.44L7.71,6.09L7.28,5.82L6.81,5.66L1.55,5.60ZM13.05,2.85L14.25,2.85L22.76,8.37L22.72,8.74L22.53,9.45L22.25,10.12L21.87,10.74L21.40,11.30L20.83,11.45L21.08,11.60L21.63,12.21L22.09,12.90L22.44,13.64L22.67,14.43L22.79,15.25L22.78,16.07L22.65,16.88L22.40,17.67L22.04,18.41L21.58,19.09L21.01,19.69L20.37,20.20L19.65,20.61L18.89,20.91L18.08,21.09L17.26,21.15L12.90,21.15L12.90,18.40L17.26,18.40L17.88,18.33L18.47,18.12L19.00,17.79L19.44,17.35L19.77,16.82L19.98,16.23L20.05,15.61L19.98,14.99L19.77,14.40L19.44,13.88L19.00,13.43L18.47,13.10L17.88,12.90L15.83,12.83L15.83,10.08L17.81,10.08L18.31,10.02L18.78,9.85L19.21,9.59L19.56,9.23L19.83,8.81L19.99,8.34L20.05,7.84L19.99,7.34L19.83,6.87L19.56,6.44L19.21,6.09L18.78,5.82L18.31,5.66L13.05,5.60Z"
    const val MASTER_PIECE_PATH_DATA = "M17.20,2.60L18.19,2.60L18.92,2.66L19.63,2.82L20.31,3.08L20.94,3.43L21.52,3.88L22.02,4.40L22.45,4.99L22.78,5.64L23.02,6.33L23.03,6.39Z"
}

private val MasterMonogramPaths = MonogramPaths(
    bodyPathData = Cut33MonogramVectorData.MASTER_BODY_PATH_DATA,
    piecePathData = Cut33MonogramVectorData.MASTER_PIECE_PATH_DATA
)

private val CompactMonogramPaths = MonogramPaths(
    bodyPathData = "M1.55,2.85L6.26,2.85L6.99,2.90L7.70,3.06L8.38,3.32L9.02,3.67L9.60,4.11L10.11,4.63L10.54,5.22L10.88,5.86L11.12,6.55L11.26,7.27L11.30,7.99L11.23,8.72L11.06,9.43L10.79,10.10L10.42,10.73L9.97,11.30L9.40,11.45L9.65,11.60L10.19,12.22L10.63,12.92L10.97,13.67L11.19,14.46L11.29,15.28L11.27,16.10L11.13,16.91L10.88,17.69L10.51,18.43L10.04,19.10L9.47,19.70L8.82,20.21L8.10,20.61L7.34,20.91L6.53,21.09L5.71,21.15L1.40,21.15L1.40,18.20L5.71,18.20L6.30,18.13L6.86,17.94L7.36,17.62L7.77,17.21L8.09,16.71L8.28,16.15L8.35,15.56L8.28,14.98L8.09,14.42L7.77,13.92L7.36,13.50L6.86,13.19L6.30,12.99L4.33,12.93L4.33,9.98L6.26,9.98L6.73,9.92L7.17,9.77L7.56,9.52L7.89,9.19L8.14,8.79L8.30,8.35L8.35,7.89L8.30,7.42L8.14,6.98L7.89,6.59L7.56,6.26L7.17,6.01L6.73,5.85L1.55,5.80ZM13.05,2.85L13.70,2.85L22.70,8.85L22.56,9.43L22.29,10.10L21.92,10.73L21.47,11.30L20.90,11.45L21.15,11.60L21.69,12.22L22.13,12.92L22.47,13.67L22.69,14.46L22.79,15.28L22.77,16.10L22.63,16.91L22.38,17.69L22.01,18.43L21.54,19.10L20.97,19.70L20.32,20.21L19.60,20.61L18.84,20.91L18.03,21.09L17.21,21.15L12.90,21.15L12.90,18.20L17.21,18.20L17.80,18.13L18.36,17.94L18.86,17.62L19.27,17.21L19.59,16.71L19.78,16.15L19.85,15.56L19.78,14.98L19.59,14.42L19.27,13.92L18.86,13.50L18.36,13.19L17.80,12.99L15.83,12.93L15.83,9.98L17.76,9.98L18.23,9.92L18.67,9.77L19.06,9.52L19.39,9.19L19.64,8.79L19.80,8.35L19.85,7.89L19.80,7.42L19.64,6.98L19.46,6.69L18.20,5.85L13.05,5.80Z",
    piecePathData = "M17.29,2.56L18.19,2.56L18.92,2.61L19.63,2.77L20.31,3.03L20.95,3.38L21.53,3.82L22.04,4.34L22.47,4.93L22.81,5.58L23.05,6.26L23.08,6.43Z"
)

private val MicroMonogramPaths = MonogramPaths(
    bodyPathData = "M1.55,2.85L6.17,2.85L6.90,2.90L7.61,3.06L8.30,3.31L8.94,3.66L9.52,4.09L10.04,4.61L10.48,5.19L10.83,5.83L11.09,6.51L11.24,7.22L11.30,7.95L11.25,8.67L11.10,9.39L10.85,10.07L10.51,10.71L10.07,11.30L9.52,11.45L9.77,11.60L10.29,12.24L10.71,12.95L11.02,13.71L11.22,14.51L11.30,15.33L11.26,16.15L11.10,16.96L10.83,17.74L10.45,18.46L9.97,19.13L9.39,19.72L8.74,20.22L8.02,20.62L7.25,20.91L6.45,21.09L5.63,21.15L1.40,21.15L1.40,17.85L5.63,17.85L6.15,17.79L6.66,17.61L7.11,17.33L7.48,16.96L7.76,16.51L7.94,16.00L8.00,15.48L7.94,14.95L7.76,14.45L7.48,14.00L7.11,13.62L6.66,13.34L6.15,13.16L4.33,13.10L4.33,9.80L6.17,9.80L6.58,9.76L6.97,9.62L7.31,9.40L7.60,9.11L7.82,8.77L7.95,8.38L8.00,7.98L7.95,7.57L7.82,7.18L7.60,6.84L7.31,6.55L6.97,6.33L6.58,6.20L1.55,6.15ZM13.05,2.90L22.62,9.28L22.60,9.39L22.35,10.07L22.01,10.71L21.57,11.30L21.02,11.45L21.27,11.60L21.79,12.24L22.21,12.95L22.52,13.71L22.72,14.51L22.80,15.33L22.76,16.15L22.60,16.96L22.33,17.74L21.95,18.46L21.47,19.13L20.89,19.72L20.24,20.22L19.52,20.62L18.75,20.91L17.95,21.09L17.13,21.15L12.90,21.15L12.90,17.85L17.13,17.85L17.65,17.79L18.16,17.61L18.61,17.33L18.98,16.96L19.26,16.51L19.44,16.00L19.50,15.48L19.44,14.95L19.26,14.45L18.98,14.00L18.61,13.62L18.16,13.34L17.65,13.16L15.83,13.10L15.83,9.80L17.67,9.80L18.08,9.76L18.47,9.62L18.81,9.40L19.10,9.11L19.32,8.77L19.45,8.38L19.50,7.98L19.45,7.57L19.32,7.18L19.21,7.01L17.99,6.19L13.05,6.15Z",
    piecePathData = "M17.06,2.53L18.16,2.53L18.88,2.58L19.60,2.73L20.28,2.99L20.92,3.34L21.50,3.77L22.02,4.29L22.46,4.87L22.81,5.51L23.07,6.19L23.16,6.59Z"
)

/**
 * Expresión A — Monograma Estructural 33 sin caja exterior (§2.2 & §2.3).
 * Selecciona automáticamente la talla óptica según su tamaño renderizado.
 */
@Composable
fun Cut33Monogram(
    size: Dp,
    modifier: Modifier = Modifier,
    opticalSize: MonogramOpticalSize = when {
        size >= 48.dp -> MonogramOpticalSize.MASTER
        size >= 20.dp -> MonogramOpticalSize.COMPACT
        else -> MonogramOpticalSize.MICRO
    },
    monochrome: Boolean = false,
    bodyColor: Color = Cut33Theme.colors.inkPrimary,
    accentColor: Color = Cut33Theme.colors.accentVermilion,
    contentDescription: String? = null
) {
    val rawPaths = when (opticalSize) {
        MonogramOpticalSize.MASTER -> MasterMonogramPaths
        MonogramOpticalSize.COMPACT -> CompactMonogramPaths
        MonogramOpticalSize.MICRO -> MicroMonogramPaths
    }

    val baseBodyPath = remember(rawPaths) {
        PathParser().parsePathString(rawPaths.bodyPathData).toPath()
    }
    val basePiecePath = remember(rawPaths) {
        PathParser().parsePathString(rawPaths.piecePathData).toPath()
    }

    val semanticsModifier = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else {
        modifier
    }

    val pieceTint = if (monochrome) bodyColor else accentColor
    Box(
        modifier = semanticsModifier
            .size(size)
            .drawWithCache {
                val sx = this.size.width / 24f
                val sy = this.size.height / 24f
                val matrix = Matrix().apply { scale(sx, sy) }

                val scaledBody = Path().apply {
                    addPath(baseBodyPath)
                    transform(matrix)
                }
                val scaledPiece = Path().apply {
                    addPath(basePiecePath)
                    transform(matrix)
                }

                onDrawBehind {
                    drawPath(path = scaledBody, color = bodyColor)
                    drawPath(path = scaledPiece, color = pieceTint)
                }
            }
    )
}

/**
 * Expresión B — Wordmark Editorial "CUT 33" (§2.2):
 * "CUT" en Instrument Sans SemiBold (-0.03 em) + espacio de 0.34 em + Monograma 33 sin caja.
 */
@Composable
fun Cut33Wordmark(
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 20.sp,
    bodyColor: Color = Cut33Theme.colors.inkPrimary,
    accentColor: Color = Cut33Theme.colors.accentVermilion
) {
    val density = LocalDensity.current
    val spaceWidth = with(density) { (fontSize * 0.34f).toDp() }
    val monogramSize = with(density) { (fontSize * 0.98f).toDp() }
    val appTitle = stringResource(id = R.string.app_name)
    val cutLabel = stringResource(id = R.string.brand_wordmark_cut)

    Row(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = appTitle
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        Text(
            text = cutLabel,
            fontFamily = InstrumentSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize,
            lineHeight = fontSize * 1.1f,
            letterSpacing = (-0.03).em,
            color = bodyColor
        )
        Spacer(modifier = Modifier.width(spaceWidth))
        Cut33Monogram(
            size = monogramSize,
            bodyColor = bodyColor,
            accentColor = accentColor
        )
    }
}
