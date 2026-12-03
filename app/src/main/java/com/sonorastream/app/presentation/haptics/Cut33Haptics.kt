package com.sonorastream.app.presentation.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView

enum class Cut33HapticTier {
    LRA_PRIMITIVES, // Nivel 1: Android 12+ con soporte de primitivas LRA
    EFFECT_CLICKS,  // Nivel 2: Android 10-11 o sin primitivas completas
    ERM_MINIMAL     // Nivel 3: Motores ERM antiguos (pulso solo en Play/Pausa)
}

enum class Cut33HapticEvent {
    PLAY_PAUSE,
    SAVE_SHELF,
    SCRUB_TICK,
    SIDE_FLIP_THUD,
    OBI_REVEAL
}

/**
 * Puente háptico nativo en 3 niveles (CUT 33 v7.0 §9.4):
 * - Nivel 1: Primitivas LRA (PRIMITIVE_CLICK, LOW_TICK+TICK, TICK, THUD, QUICK_RISE).
 * - Nivel 2: Degradación a EFFECT_CLICK / EFFECT_TICK vía HapticFeedbackConstants.
 * - Nivel 3: Pulso breve exclusivo en Play/Pausa y silencio háptico absoluto en scrubbing y transiciones.
 */
class Cut33HapticsController(
    context: Context,
    private val view: View
) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    val tier: Cut33HapticTier = detectTier(vibrator)

    fun perform(event: Cut33HapticEvent) {
        val vib = vibrator
        if (vib == null || !vib.hasVibrator()) return

        when (tier) {
            Cut33HapticTier.LRA_PRIMITIVES -> performLevel1(vib, event)
            Cut33HapticTier.EFFECT_CLICKS -> performLevel2(event)
            Cut33HapticTier.ERM_MINIMAL -> performLevel3(vib, event)
        }
    }

    private fun performLevel1(vib: Vibrator, event: Cut33HapticEvent) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            performLevel2(event)
            return
        }
        val composition = VibrationEffect.startComposition()
        when (event) {
            Cut33HapticEvent.PLAY_PAUSE -> {
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.75f)
            }
            Cut33HapticEvent.SAVE_SHELF -> {
                composition
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.55f)
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.70f, 45)
            }
            Cut33HapticEvent.SCRUB_TICK -> {
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.35f)
            }
            Cut33HapticEvent.SIDE_FLIP_THUD -> {
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 0.55f)
            }
            Cut33HapticEvent.OBI_REVEAL -> {
                composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.40f)
            }
        }
        runCatching { vib.vibrate(composition.compose()) }
    }

    private fun performLevel2(event: Cut33HapticEvent) {
        val constant = when (event) {
            Cut33HapticEvent.PLAY_PAUSE,
            Cut33HapticEvent.SAVE_SHELF,
            Cut33HapticEvent.SIDE_FLIP_THUD -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
            }
            Cut33HapticEvent.SCRUB_TICK,
            Cut33HapticEvent.OBI_REVEAL -> HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(constant)
    }

    private fun performLevel3(vib: Vibrator, event: Cut33HapticEvent) {
        // Silencio háptico total en scrubbing, transiciones y acciones secundarias para evitar zumbido ERM
        if (event != Cut33HapticEvent.PLAY_PAUSE) return

        runCatching {
            vib.vibrate(VibrationEffect.createOneShot(18L, 140))
        }
    }

    private fun detectTier(vib: Vibrator?): Cut33HapticTier {
        if (vib == null || !vib.hasVibrator()) return Cut33HapticTier.ERM_MINIMAL

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val allPrimitivesSupported = runCatching {
                vib.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                    VibrationEffect.Composition.PRIMITIVE_THUD,
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
                )
            }.getOrDefault(false)

            if (allPrimitivesSupported) {
                return Cut33HapticTier.LRA_PRIMITIVES
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return Cut33HapticTier.EFFECT_CLICKS
        }

        return Cut33HapticTier.ERM_MINIMAL
    }
}

@Composable
fun rememberCut33Haptics(): Cut33HapticsController {
    val context = LocalContext.current
    val view = LocalView.current
    return remember(context, view) {
        Cut33HapticsController(context = context, view = view)
    }
}
