package com.sonorastream.app.presentation.components

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory
import com.sonorastream.app.R
import com.sonorastream.app.presentation.components.brand.Cut33Icons
import com.sonorastream.app.presentation.theme.Cut33Theme

/**
 * Selector nativo de salida Google Cast / MediaRouter (v7.0 §8.3 & §9).
 * Se oculta automáticamente si no existen rutas Cast ni Play Services disponibles
 * en el dispositivo, evitando controles sin salida funcional.
 */
@Composable
fun CastRouteButton(
    modifier: Modifier = Modifier,
    tintColor: Color = Cut33Theme.colors.inkPrimary
) {
    val context = LocalContext.current
    val contentDesc = stringResource(id = R.string.cast_output_desc)
    val tintArgb = tintColor.toArgb()

    val themedContext = remember(context) {
        ContextThemeWrapper(context, androidx.appcompat.R.style.Theme_AppCompat_DayNight)
    }

    AndroidView(
        factory = {
            createConfiguredMediaRouteButton(
                themedContext = themedContext,
                tintArgb = tintArgb,
                contentDesc = contentDesc
            )
        },
        update = { button ->
            button.contentDescription = contentDesc
            applyCastTint(themedContext, button, tintArgb)
        },
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .testTag("cast_route_button")
    )
}

private fun createConfiguredMediaRouteButton(
    themedContext: Context,
    tintArgb: Int,
    contentDesc: String
): MediaRouteButton {
    return MediaRouteButton(themedContext).apply {
        contentDescription = contentDesc
        minimumWidth = (48 * themedContext.resources.displayMetrics.density).toInt()
        minimumHeight = (48 * themedContext.resources.displayMetrics.density).toInt()
        val castBound = runCatching {
            CastButtonFactory.setUpMediaRouteButton(themedContext, this)
            true
        }.getOrDefault(false)
        if (!castBound) {
            visibility = android.view.View.GONE
        } else {
            applyCastTint(themedContext, this, tintArgb)
        }
    }
}

private fun applyCastTint(
    context: Context,
    button: MediaRouteButton,
    tintArgb: Int
) {
    val drawable = ContextCompat.getDrawable(context, Cut33Icons.Cast)?.mutate() ?: return
    DrawableCompat.setTint(drawable, tintArgb)
    button.setRemoteIndicatorDrawable(drawable)
}
