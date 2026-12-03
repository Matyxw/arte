package com.sonorastream.app.presentation.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalCut33Colors = staticCompositionLocalOf { ListeningRoomColors }
val LocalCut33Typography = staticCompositionLocalOf { Cut33Typography() }
val LocalCut33Shapes = staticCompositionLocalOf { Cut33Shapes() }
val LocalCut33Spacing = staticCompositionLocalOf { Cut33Spacing() }

object Cut33Theme {
    val colors: Cut33Colors
        @Composable
        @ReadOnlyComposable
        get() = LocalCut33Colors.current

    val typography: Cut33Typography
        @Composable
        @ReadOnlyComposable
        get() = LocalCut33Typography.current

    val shapes: Cut33Shapes
        @Composable
        @ReadOnlyComposable
        get() = LocalCut33Shapes.current

    val spacing: Cut33Spacing
        @Composable
        @ReadOnlyComposable
        get() = LocalCut33Spacing.current
}

/**
 * Tema raíz de CUT 33 (v7.0):
 * - Desactiva color dinámico del sistema operativo y surfaceTint de Material 3.
 * - Purga el Ripple expansivo de Material 3 mediante LocalRippleConfiguration = null.
 * - Sincroniza polaridad de barras del sistema con WindowInsetsControllerCompat.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Cut33Theme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val cut33Colors = if (darkTheme) ListeningRoomColors else SleeveColors
    val cut33Typography = Cut33Typography()
    val cut33Shapes = Cut33Shapes()
    val cut33Spacing = Cut33Spacing()

    val materialColorScheme = if (darkTheme) {
        darkColorScheme(
            primary = cut33Colors.accentVermilion,
            onPrimary = cut33Colors.inkOnAccent,
            primaryContainer = cut33Colors.bgSurface2,
            onPrimaryContainer = cut33Colors.inkPrimary,
            secondary = cut33Colors.inkSecondary,
            onSecondary = cut33Colors.bgCanvas,
            background = cut33Colors.bgCanvas,
            onBackground = cut33Colors.inkPrimary,
            surface = cut33Colors.bgSurface1,
            onSurface = cut33Colors.inkPrimary,
            surfaceVariant = cut33Colors.bgSurface2,
            onSurfaceVariant = cut33Colors.inkSecondary,
            surfaceContainerLowest = cut33Colors.bgCanvas,
            surfaceContainerLow = cut33Colors.bgSurface1,
            surfaceContainer = cut33Colors.bgSurface1,
            surfaceContainerHigh = cut33Colors.bgSurface2,
            surfaceContainerHighest = cut33Colors.bgElevated,
            surfaceTint = Color.Transparent,
            outline = cut33Colors.borderSubtle,
            outlineVariant = cut33Colors.borderStrong,
            error = cut33Colors.semanticDanger,
            onError = cut33Colors.inkOnAccent
        )
    } else {
        lightColorScheme(
            primary = cut33Colors.accentVermilion,
            onPrimary = cut33Colors.inkOnAccent,
            primaryContainer = cut33Colors.bgSurface2,
            onPrimaryContainer = cut33Colors.inkPrimary,
            secondary = cut33Colors.inkSecondary,
            onSecondary = cut33Colors.bgCanvas,
            background = cut33Colors.bgCanvas,
            onBackground = cut33Colors.inkPrimary,
            surface = cut33Colors.bgSurface1,
            onSurface = cut33Colors.inkPrimary,
            surfaceVariant = cut33Colors.bgSurface2,
            onSurfaceVariant = cut33Colors.inkSecondary,
            surfaceContainerLowest = cut33Colors.bgCanvas,
            surfaceContainerLow = cut33Colors.bgSurface1,
            surfaceContainer = cut33Colors.bgSurface1,
            surfaceContainerHigh = cut33Colors.bgSurface2,
            surfaceContainerHighest = cut33Colors.bgElevated,
            surfaceTint = Color.Transparent,
            outline = cut33Colors.borderSubtle,
            outlineVariant = cut33Colors.borderStrong,
            error = cut33Colors.semanticDanger,
            onError = cut33Colors.inkOnAccent
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity()
            activity?.window?.let { window ->
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalCut33Colors provides cut33Colors,
        LocalCut33Typography provides cut33Typography,
        LocalCut33Shapes provides cut33Shapes,
        LocalCut33Spacing provides cut33Spacing,
        LocalRippleConfiguration provides null
    ) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = cut33Typography.toMaterialTypography(),
            shapes = cut33Shapes.toMaterialShapes(),
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
