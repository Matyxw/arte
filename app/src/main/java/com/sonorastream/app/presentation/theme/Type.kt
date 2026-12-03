package com.sonorastream.app.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.sonorastream.app.R

/**
 * Las Tres Voces Tipográficas de CUT 33 (v7.0 · SIL OFL 1.1 locales en res/font):
 * - Instrument Sans (variable fvar wght 400..700): Herramienta y UI con pesos reales 400/500/600/700.
 * - Newsreader (variable fvar opsz 6..72, wght 200..800 + archivo Italic dedicado): Palabra humana sin faux-italic.
 * - IBM Plex Mono (archivos estáticos dedicados Regular 400 y Medium 500): Telemetría numérica (tnum).
 */
@OptIn(ExperimentalTextApi::class)
val InstrumentSansFontFamily = FontFamily(
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.Normal,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.width(100f)
        )
    ),
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.Medium,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.width(100f)
        )
    ),
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.SemiBold,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(600),
            FontVariation.width(100f)
        )
    ),
    Font(
        resId = R.font.instrument_sans,
        weight = FontWeight.Bold,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.width(100f)
        )
    )
)

@OptIn(ExperimentalTextApi::class)
val NewsreaderFontFamily = FontFamily(
    Font(
        resId = R.font.newsreader,
        weight = FontWeight.Normal,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.Setting("opsz", 18f)
        )
    ),
    Font(
        resId = R.font.newsreader_italic,
        weight = FontWeight.Normal,
        style = FontStyle.Italic,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(400),
            FontVariation.Setting("opsz", 18f)
        )
    ),
    Font(
        resId = R.font.newsreader,
        weight = FontWeight.Medium,
        style = FontStyle.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.Setting("opsz", 18f)
        )
    )
)

val IbmPlexMonoFontFamily = FontFamily(
    Font(resId = R.font.ibm_plex_mono_regular, weight = FontWeight.Normal),
    Font(resId = R.font.ibm_plex_mono_medium, weight = FontWeight.Medium)
)

@Immutable
data class Cut33Typography(
    val displayHero: TextStyle = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 36.sp, // Holgura segura para diacríticos Á/É/Ñ al 200% en API 36
        letterSpacing = (-0.03).em,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    val albumTitle: TextStyle = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.022).em,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    val sectionTitle: TextStyle = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 23.sp,
        letterSpacing = (-0.015).em,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    val trackTitle: TextStyle = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.005).em,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    val bodyUI: TextStyle = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.em,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    val labelUI: TextStyle = TextStyle(
        fontFamily = InstrumentSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.06.em,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    val editorialLead: TextStyle = TextStyle(
        fontFamily = NewsreaderFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.em,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    val editorialBody: TextStyle = TextStyle(
        fontFamily = NewsreaderFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.5.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.em,
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    ),
    val archiveMono: TextStyle = TextStyle(
        fontFamily = IbmPlexMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.04.em,
        fontFeatureSettings = "tnum",
        platformStyle = PlatformTextStyle(includeFontPadding = true)
    )
)

internal fun Cut33Typography.toMaterialTypography(): Typography = Typography(
    displaySmall = displayHero,
    headlineMedium = albumTitle,
    titleLarge = albumTitle,
    titleMedium = sectionTitle,
    titleSmall = trackTitle,
    bodyLarge = editorialBody,
    bodyMedium = bodyUI,
    bodySmall = bodyUI.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = trackTitle,
    labelMedium = labelUI,
    labelSmall = labelUI.copy(fontSize = 10.5.sp, lineHeight = 14.sp)
)
