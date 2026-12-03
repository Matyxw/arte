package com.sonorastream.app.presentation.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Los 6 presets físicos amortiguados de CUT 33 (v7.0 §9.4, ζ ∈ [0.83, 0.93]):
 * Cero rebotes gomosos; con animaciones del sistema desactivadas conmutan a fundido limpio de 120 ms.
 */
object Cut33Motion {
    const val REDUCED_FADE_MS = 120
    const val AMBIENT_FADE_MS = 650

    fun <T> switchDetentSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) tween(REDUCED_FADE_MS)
        else spring(stiffness = 520f, dampingRatio = 0.84f)

    fun <T> tabSnapSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) tween(REDUCED_FADE_MS)
        else spring(stiffness = 420f, dampingRatio = 0.86f)

    fun <T> stageSheetSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) tween(REDUCED_FADE_MS)
        else spring(stiffness = 300f, dampingRatio = 0.90f)

    fun <T> obiRevealSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) tween(REDUCED_FADE_MS)
        else spring(stiffness = 260f, dampingRatio = 0.90f)

    fun <T> faderScrubSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reducedMotion) tween(REDUCED_FADE_MS)
        else spring(stiffness = 600f, dampingRatio = 0.92f)

    fun <T> ambientFadeSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<T> =
        tween(
            durationMillis = if (reducedMotion) REDUCED_FADE_MS else AMBIENT_FADE_MS,
            easing = FastOutSlowInEasing
        )

    fun switchDetentFloat(): SpringSpec<Float> = spring(stiffness = 520f, dampingRatio = 0.84f)
    fun stageSheetFloat(): SpringSpec<Float> = spring(stiffness = 300f, dampingRatio = 0.90f)
    fun obiRevealFloat(): SpringSpec<Float> = spring(stiffness = 260f, dampingRatio = 0.90f)
    fun faderScrubFloat(): SpringSpec<Float> = spring(stiffness = 600f, dampingRatio = 0.92f)

    fun colorTransitionSpec(reducedMotion: Boolean = false): FiniteAnimationSpec<Color> =
        tween(durationMillis = if (reducedMotion) REDUCED_FADE_MS else 260)
}

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) { isSystemAnimationDisabled(context) }
}

private fun isSystemAnimationDisabled(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1.0f
        )
        scale == 0f
    }.getOrDefault(false)
}
