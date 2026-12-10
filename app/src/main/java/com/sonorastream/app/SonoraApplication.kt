package com.sonorastream.app

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.annotation.OptIn
import androidx.glance.appwidget.updateAll
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.SimpleCache
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.sonorastream.app.di.IoDispatcher
import com.sonorastream.app.di.MediaHttpClient
import com.sonorastream.app.widget.Cut33GlanceWidget
import com.sonorastream.app.widget.Cut33WidgetRefreshBridge
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okio.Path.Companion.toOkioPath
import java.io.File
import javax.inject.Inject

/**
 * Punto de entrada de la aplicación que inicializa Dagger Hilt,
 * provee configuración lazy de WorkManager, precalienta SimpleCache y alias de launcher
 * en Dispatchers.IO fuera del hilo principal y configura Coil 3 compartido.
 */
@HiltAndroidApp
class SonoraApplication : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    @Inject
    @MediaHttpClient
    lateinit var mediaOkHttpClient: OkHttpClient

    @Inject
    @IoDispatcher
    lateinit var ioDispatcher: CoroutineDispatcher

    @Inject
    @OptIn(UnstableApi::class)
    lateinit var simpleCacheLazy: Lazy<SimpleCache>

    private val appScope by lazy { CoroutineScope(SupervisorJob() + ioDispatcher) }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setExecutor(ioDispatcher.asExecutor())
            .setTaskExecutor(ioDispatcher.asExecutor())
            .build()

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        Cut33WidgetRefreshBridge.refreshCallback = { ctx ->
            Cut33GlanceWidget().updateAll(ctx.applicationContext)
        }
        appScope.launch {
            ensureLauncherAliasActive()
            runCatching { simpleCacheLazy.get() }
        }
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { mediaOkHttpClient }))
            }
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "cut33_image_cache").toOkioPath())
                    .maxSizeBytes(250L * 1024L * 1024L)
                    .build()
            }
            .build()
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
