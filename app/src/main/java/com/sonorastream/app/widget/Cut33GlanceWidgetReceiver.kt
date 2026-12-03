package com.sonorastream.app.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/**
 * Receptor oficial del widget 4x2 de CUT 33 para la pantalla de inicio.
 */
class Cut33GlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = Cut33GlanceWidget()
}
