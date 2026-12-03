package com.sonorastream.app

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.glance.appwidget.updateAll
import com.sonorastream.app.widget.Cut33GlanceWidget
import com.sonorastream.app.widget.Cut33WidgetRefreshBridge
import dagger.hilt.android.HiltAndroidApp

/**
 * Punto de entrada de la aplicación que inicializa el contenedor
 * raíz de dependencias de Dagger Hilt y garantiza la integridad del lanzador.
 */
@HiltAndroidApp
class SonoraApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        ensureLauncherAliasActive()
        Cut33WidgetRefreshBridge.refreshCallback = { ctx ->
            Cut33GlanceWidget().updateAll(ctx.applicationContext)
        }
    }

    private fun ensureLauncherAliasActive() {
        runCatching {
            val pm = packageManager
            val roomAlias = ComponentName(packageName, "$packageName.LauncherRoomAlias")
            val paperAlias = ComponentName(packageName, "$packageName.LauncherPaperAlias")
            val roomState = pm.getComponentEnabledSetting(roomAlias)
            val paperState = pm.getComponentEnabledSetting(paperAlias)

            val roomDisabled = roomState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            val paperDisabled = paperState == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                paperState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT

            if (roomDisabled && paperDisabled) {
                pm.setComponentEnabledSetting(
                    roomAlias,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
