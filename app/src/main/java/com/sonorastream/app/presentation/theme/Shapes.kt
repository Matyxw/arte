package com.sonorastream.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Geometría estricta de CUT 33 (retícula 4/8 dp):
 * - Portadas y retratos: 0 dp estrictos.
 * - Botones, buscador y chips: 4 dp.
 * - Bottom Sheets y menús contextuales: 8 dp solo en bordes superiores.
 */
@Immutable
data class Cut33Shapes(
    val artwork: Shape = RectangleShape,
    val control: RoundedCornerShape = RoundedCornerShape(4.dp),
    val sheetTop: RoundedCornerShape = RoundedCornerShape(
        topStart = 8.dp,
        topEnd = 8.dp,
        bottomStart = 0.dp,
        bottomEnd = 0.dp
    )
)

@Immutable
data class Cut33Spacing(
    val micro: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val screenHorizontal: Dp = 20.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val minTouchTarget: Dp = 48.dp,
    val trackRowMinHeight: Dp = 56.dp,
    val bottomBarMinHeight: Dp = 58.dp,
    val navigationRailWidth: Dp = 72.dp
)

internal fun Cut33Shapes.toMaterialShapes(): Shapes = Shapes(
    extraSmall = control,
    small = control,
    medium = control,
    large = sheetTop,
    extraLarge = sheetTop
)
