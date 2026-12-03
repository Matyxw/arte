package com.sonorastream.app.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Tokens cromáticos canónicos de CUT 33 (v7.0) calibrados en espacio perceptual OKLCH/Oklab.
 * Prohíbe explícitamente #000000, #121212, #FFFFFF y cualquier color dinámico del sistema.
 */
@Immutable
data class Cut33Colors(
    val isDark: Boolean,
    val bgCanvas: Color,
    val bgSurface1: Color,
    val bgSurface2: Color,
    val bgElevated: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accentVermilion: Color,
    val accentVermilionTx: Color,
    val inkOnAccent: Color,
    val accentBrass: Color,
    val semanticHuman: Color,
    val semanticWarning: Color,
    val semanticDanger: Color
) {
    /**
     * Regla de Seguridad en Modo Papel (§3.3): sobre bg.surface-2 en modo claro
     * queda prohibido ink.muted (4.31:1) y se promueve automáticamente a ink.secondary (6.52:1 AA).
     */
    val inkOnSurface2: Color
        get() = if (isDark) inkMuted else inkSecondary

    /**
     * Guarda perimetral de contraste de 0.5 dp para portadas 1:1 (Ley I):
     * 8% en Listening Room / 10% en Sleeve Papel.
     */
    val artworkGuardBorder: Color
        get() = inkPrimary.copy(alpha = if (isDark) 0.08f else 0.10f)
}

val ListeningRoomColors = Cut33Colors(
    isDark = true,
    bgCanvas = Color(0xFF120F0C),
    bgSurface1 = Color(0xFF1C1814),
    bgSurface2 = Color(0xFF26221E),
    bgElevated = Color(0xFF302B26),
    borderSubtle = Color(0xFF38332F),
    borderStrong = Color(0xFF58534D),
    inkPrimary = Color(0xFFEDE9E1),
    inkSecondary = Color(0xFFBEB8B0),
    inkMuted = Color(0xFF9B968F),
    accentVermilion = Color(0xFFF26537),
    accentVermilionTx = Color(0xFFFB794A),
    inkOnAccent = Color(0xFF120F0C),
    accentBrass = Color(0xFFE5B061),
    semanticHuman = Color(0xFF7FC68A),
    semanticWarning = Color(0xFFEFB949),
    semanticDanger = Color(0xFFF86B62)
)

val SleeveColors = Cut33Colors(
    isDark = false,
    bgCanvas = Color(0xFFF6F2EA),
    bgSurface1 = Color(0xFFEEE9E0),
    bgSurface2 = Color(0xFFE2DCD3),
    bgElevated = Color(0xFFFCFAF6),
    borderSubtle = Color(0xFFD1CBC2),
    borderStrong = Color(0xFF9E978E),
    inkPrimary = Color(0xFF181410),
    inkSecondary = Color(0xFF4F4944),
    inkMuted = Color(0xFF69645D),
    accentVermilion = Color(0xFFBB310E),
    accentVermilionTx = Color(0xFFAD2D13),
    inkOnAccent = Color(0xFFFCFAF6),
    accentBrass = Color(0xFF885A10),
    semanticHuman = Color(0xFF296C3C),
    semanticWarning = Color(0xFF8A5B12),
    semanticDanger = Color(0xFFB51E26)
)

/**
 * Desplaza la luminosidad perceptual en Oklab (e.g. -0.06f en estado Pressed del CTA Bermellón).
 */
fun Color.shiftOklabLightness(deltaL: Float): Color {
    val oklab = convert(ColorSpaces.Oklab)
    val nextL = (oklab.red + deltaL).coerceIn(0f, 1f)
    return Color(
        red = nextL,
        green = oklab.green,
        blue = oklab.blue,
        alpha = oklab.alpha,
        colorSpace = ColorSpaces.Oklab
    ).convert(ColorSpaces.Srgb)
}

/**
 * Calcula el tinte perceptual acotado para Ambient Bleed según §3.4 usando ColorSpaces.Oklab.
 */
fun Color.toAmbientBleedHalo(isDark: Boolean): Color {
    val oklab = convert(ColorSpaces.Oklab)
    val lSrc = oklab.red
    val a = oklab.green
    val b = oklab.blue
    val cSrc = hypot(a, b)
    val hue = atan2(b, a)

    if (cSrc < 0.025f) {
        return if (isDark) Color(0xFF1C1814) else Color(0xFFEDE8DE)
    }

    val (targetL, targetC) = if (isDark) {
        (0.195f + 0.037f * lSrc).coerceIn(0.195f, 0.232f) to
            (0.28f * cSrc).coerceIn(0.018f, 0.046f)
    } else {
        (0.918f + 0.024f * lSrc).coerceIn(0.918f, 0.942f) to
            (0.15f * cSrc).coerceIn(0.012f, 0.028f)
    }

    return Color(
        red = targetL,
        green = targetC * cos(hue),
        blue = targetC * sin(hue),
        alpha = 1f,
        colorSpace = ColorSpaces.Oklab
    ).convert(ColorSpaces.Srgb)
}
