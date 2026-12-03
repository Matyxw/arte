package com.sonorastream.app.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sonorastream.app.presentation.components.brand.Cut33Monogram
import com.sonorastream.app.presentation.navigation.Screen
import com.sonorastream.app.presentation.theme.Cut33Motion
import com.sonorastream.app.presentation.theme.Cut33Theme
import com.sonorastream.app.presentation.theme.rememberReducedMotion

/**
 * Barra de Navegación Inferior Propietaria de CUT 33 (v7.0 §5.1 & §4):
 * - Cero píldora ovalada de Material 3.
 * - Altura mínima 58 dp sobre bg.canvas + filete superior 0.5 dp en border.subtle.
 * - Tab activo marcado con ink.primary + micro-trazo superior de 2 x 14 dp en Lathe Vermilion animado con TabSnap.
 * - Resiliencia al escalado hasta 200%: >1.35x fuerza 1 línea; >1.6x pasa a modo solo-ícono con TalkBack.
 */
@Composable
fun Cut33BottomBar(
    currentRoute: String?,
    onSelectDestination: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val reducedMotion = rememberReducedMotion()
    val fontScale = LocalDensity.current.fontScale
    val showLabels = fontScale <= 1.6f
    val clampSingleLine = fontScale > 1.35f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.bgCanvas)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.borderSubtle)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = spacing.bottomBarMinHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Screen.destinations.forEach { screen ->
                val isSelected = currentRoute == screen.route
                val label = stringResource(id = screen.labelRes)
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val isFocused by interactionSource.collectIsFocusedAsState()
                val focusColor = colors.borderStrong

                val indicatorWidth by animateDpAsState(
                    targetValue = if (isSelected) 14.dp else 0.dp,
                    animationSpec = Cut33Motion.tabSnapSpec(reducedMotion),
                    label = "tab_indicator_w_${screen.route}"
                )
                val itemInk by animateColorAsState(
                    targetValue = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                    animationSpec = Cut33Motion.colorTransitionSpec(reducedMotion),
                    label = "tab_ink_${screen.route}"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = spacing.bottomBarMinHeight)
                        .background(if (isPressed) colors.bgSurface2 else Color.Transparent)
                        .drawBehind {
                            if (isFocused) {
                                val stroke = 2.dp.toPx()
                                drawRoundRect(
                                    color = focusColor,
                                    topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                                    size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                    style = Stroke(width = stroke)
                                )
                            }
                        }
                        .focusable(interactionSource = interactionSource)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectDestination(screen) }
                        )
                        .semantics {
                            selected = isSelected
                            contentDescription = label
                        }
                        .testTag("nav_tab_${screen.route}"),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (indicatorWidth > 0.dp) {
                        Box(
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .width(indicatorWidth)
                                .height(2.dp)
                                .background(colors.accentVermilion)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(id = screen.iconRes),
                            contentDescription = null,
                            tint = itemInk,
                            modifier = Modifier.size(22.dp)
                        )

                        if (showLabels) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = label,
                                style = Cut33Theme.typography.labelUI,
                                color = itemInk,
                                maxLines = 1,
                                softWrap = !clampSingleLine,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Rail Lateral Adaptativo (72 dp) para pantallas Medium y Expanded >= 600 dp (§8.9).
 * Marca el destino activo con micro-trazo vertical izquierdo de 2 x 20 dp en Lathe Vermilion animado con TabSnap.
 */
@Composable
fun Cut33NavigationRail(
    currentRoute: String?,
    onSelectDestination: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = Cut33Theme.colors
    val spacing = Cut33Theme.spacing
    val reducedMotion = rememberReducedMotion()
    val fontScale = LocalDensity.current.fontScale

    Row(
        modifier = modifier
            .fillMaxHeight()
            .width(spacing.navigationRailWidth)
            .background(colors.bgSurface1)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Cut33Monogram(
                size = 28.dp,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Screen.destinations.forEach { screen ->
                val isSelected = currentRoute == screen.route
                val label = stringResource(id = screen.labelRes)
                val interactionSource = remember { MutableInteractionSource() }
                val isPressed by interactionSource.collectIsPressedAsState()
                val isFocused by interactionSource.collectIsFocusedAsState()
                val focusColor = colors.borderStrong

                val indicatorHeight by animateDpAsState(
                    targetValue = if (isSelected) 20.dp else 0.dp,
                    animationSpec = Cut33Motion.tabSnapSpec(reducedMotion),
                    label = "rail_indicator_h_${screen.route}"
                )
                val itemInk by animateColorAsState(
                    targetValue = if (isSelected) colors.inkPrimary else colors.inkSecondary,
                    animationSpec = Cut33Motion.colorTransitionSpec(reducedMotion),
                    label = "rail_ink_${screen.route}"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(Cut33Theme.shapes.control)
                        .background(if (isPressed) colors.bgSurface2 else Color.Transparent)
                        .drawBehind {
                            if (isFocused) {
                                val stroke = 2.dp.toPx()
                                drawRoundRect(
                                    color = focusColor,
                                    topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                                    size = Size(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                                    style = Stroke(width = stroke)
                                )
                            }
                        }
                        .focusable(interactionSource = interactionSource)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelectDestination(screen) }
                        )
                        .semantics {
                            selected = isSelected
                            contentDescription = label
                        }
                        .testTag("nav_rail_${screen.route}"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (indicatorHeight > 0.dp) {
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(indicatorHeight)
                                .background(colors.accentVermilion)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            painter = painterResource(id = screen.iconRes),
                            contentDescription = null,
                            tint = itemInk,
                            modifier = Modifier.size(22.dp)
                        )
                        if (fontScale <= 1.5f) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = label,
                                style = Cut33Theme.typography.labelUI,
                                color = itemInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        VerticalDivider(thickness = 0.5.dp, color = colors.borderSubtle)
    }
}
