package com.sonorastream.app.di

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.preload.DefaultPreloadManager
import androidx.media3.exoplayer.source.preload.MediaSourceFactorySupplier
import androidx.media3.exoplayer.source.preload.TargetPreloadStatusControl
import com.sonorastream.app.BuildConfig
import com.sonorastream.app.data.offline.OfflineDownloadManager
import com.sonorastream.app.media.dsp.EbuR128AudioProcessor
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ServiceComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ServiceScoped
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import java.io.File
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Estrategia de precarga selectiva para DefaultPreloadManager:
 * Precarga el siguiente corte on-demand en caché en disco y prepara el subsiguiente,
 * evitando precargar radios en vivo.
 */
@UnstableApi
class Cut33TargetPreloadStatusControl(
    @Volatile var currentPlayingIndex: Int = 0
) : TargetPreloadStatusControl<Int, DefaultPreloadManager.PreloadStatus> {

    override fun getTargetPreloadStatus(index: Int): DefaultPreloadManager.PreloadStatus {
        val distance = index - currentPlayingIndex
        return when {
            distance == 1 -> DefaultPreloadManager.PreloadStatus.specifiedRangeCached(30_000L)
            distance == 2 -> DefaultPreloadManager.PreloadStatus.PRELOAD_STATUS_TRACKS_SELECTED
            abs(distance) <= 3 -> DefaultPreloadManager.PreloadStatus.PRELOAD_STATUS_SOURCE_PREPARED
            else -> DefaultPreloadManager.PreloadStatus.PRELOAD_STATUS_NOT_PRELOADED
        }
    }
}

/**
 * DataSource inteligente que enruta hacia SimpleCache únicamente los streams con `key`
 * (pistas bajo demanda de Audius) y salta completamente el caché para radios en vivo.
 */
@UnstableApi
private class VodCacheLiveBypassDataSource(
    private val cacheDataSource: DataSource,
    private val liveHttpDataSource: DataSource,
    private val fileDataSource: DataSource,
    private val offlineDownloadManager: OfflineDownloadManager
) : DataSource {

    private var activeDataSource: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        cacheDataSource.addTransferListener(transferListener)
        liveHttpDataSource.addTransferListener(transferListener)
        fileDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val key = dataSpec.key
        val localFile = if (!key.isNullOrEmpty()) {
            offlineDownloadManager.getCompletedFile(key)
        } else {
            null
        }
        if (localFile != null) {
            val localSpec = dataSpec.buildUpon()
                .setUri(Uri.fromFile(localFile))
                .setKey(null)
                .build()
            activeDataSource = fileDataSource
            return fileDataSource.open(localSpec)
        }

        val target = if (!key.isNullOrEmpty()) cacheDataSource else liveHttpDataSource
        activeDataSource = target
        return target.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return activeDataSource?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
    }

    override fun getUri(): Uri? = activeDataSource?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        activeDataSource?.responseHeaders ?: emptyMap()

    override fun close() {
        try {
            activeDataSource?.close()
        } finally {
            activeDataSource = null
        }
    }
}

/**
 * Instancia única de proceso para SimpleCache (Media3 exige una única instancia por carpeta).
 */
@Module
@InstallIn(SingletonComponent::class)
object MediaSingletonModule {

    private const val AUDIO_CACHE_BYTES = 150L * 1024L * 1024L // 150 MiB VOD

    @OptIn(UnstableApi::class)
    @Provides
    @Singleton
    fun provideSimpleCache(
        @ApplicationContext context: Context
    ): SimpleCache {
        val cacheDir = File(context.cacheDir, "cut33_audio_cache")
        val databaseProvider = StandaloneDatabaseProvider(context)
        return SimpleCache(
            cacheDir,
            LeastRecentlyUsedCacheEvictor(AUDIO_CACHE_BYTES),
            databaseProvider
        )
    }
}

/**
 * Módulo Hilt acoplado al ciclo de vida del Service (ServiceComponent).
 * Configura Media3 1.11.1 con:
 * - User-Agent Cut33/${BuildConfig.VERSION_NAME} (Android; Media3)
 * - DefaultRenderersFactory con EbuR128AudioProcessor PCM flotante 32-bit (-1.0 dBTP)
 * - DefaultPreloadManager compartiendo SimpleCache (VOD) y DefaultLoadControl
 */
@Module
@InstallIn(ServiceComponent::class)
object MediaModule {

    @Provides
    @ServiceScoped
    fun provideAudioAttributes(): AudioAttributes {
        return AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
    }

    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun provideCut33DataSourceFactory(
        @MediaHttpClient okHttpClient: OkHttpClient,
        simpleCache: SimpleCache,
        offlineDownloadManager: OfflineDownloadManager
    ): DataSource.Factory {
        val upstreamHttpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent("Cut33/${BuildConfig.VERSION_NAME} (Android; Media3)")

        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(simpleCache)
            .setUpstreamDataSourceFactory(upstreamHttpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        val fileDataSourceFactory = FileDataSource.Factory()

        return DataSource.Factory {
            VodCacheLiveBypassDataSource(
                cacheDataSource = cacheDataSourceFactory.createDataSource(),
                liveHttpDataSource = upstreamHttpFactory.createDataSource(),
                fileDataSource = fileDataSourceFactory.createDataSource(),
                offlineDownloadManager = offlineDownloadManager
            )
        }
    }

    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun provideMediaSourceFactory(
        @ApplicationContext context: Context,
        dataSourceFactory: DataSource.Factory
    ): DefaultMediaSourceFactory {
        return DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)
    }

    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun provideRenderersFactory(
        @ApplicationContext context: Context,
        ebuR128AudioProcessor: EbuR128AudioProcessor
    ): DefaultRenderersFactory {
        return object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
                    .setEnableAudioOutputPlaybackParameters(enableAudioTrackPlaybackParams)
                    .setAudioProcessorChain(
                        DefaultAudioSink.DefaultAudioProcessorChain(ebuR128AudioProcessor)
                    )
                    .build()
            }
        }
    }

    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun providePreloadStatusControl(): Cut33TargetPreloadStatusControl {
        return Cut33TargetPreloadStatusControl()
    }

    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun provideLoadControl(): DefaultLoadControl {
        return DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000
            )
            .build()
    }

    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun providePreloadManagerBuilder(
        @ApplicationContext context: Context,
        @MediaHttpClient okHttpClient: OkHttpClient,
        mediaSourceFactory: DefaultMediaSourceFactory,
        statusControl: Cut33TargetPreloadStatusControl,
        renderersFactory: DefaultRenderersFactory,
        loadControl: DefaultLoadControl,
        simpleCache: SimpleCache
    ): DefaultPreloadManager.Builder {
        val upstreamHttpFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent("Cut33/${BuildConfig.VERSION_NAME} (Android; Media3)")

        val factorySupplier = object : MediaSourceFactorySupplier {
            override fun get(): MediaSource.Factory = mediaSourceFactory
            override fun setCache(cache: Cache?): MediaSourceFactorySupplier = this
            override fun setDataSourceFactory(
                dataSourceFactory: DataSource.Factory?
            ): MediaSourceFactorySupplier = this
        }

        return DefaultPreloadManager.Builder(context, statusControl)
            .setDataSourceFactory(upstreamHttpFactory)
            .setCache(simpleCache)
            .setMediaSourceFactorySupplier(factorySupplier)
            .setRenderersFactory(renderersFactory)
            .setLoadControl(loadControl)
    }

    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun providePreloadManager(
        builder: DefaultPreloadManager.Builder
    ): DefaultPreloadManager {
        return builder.build() as DefaultPreloadManager
    }

    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun provideExoPlayer(
        @ApplicationContext context: Context,
        preloadManagerBuilder: DefaultPreloadManager.Builder,
        preloadManager: DefaultPreloadManager,
        audioAttributes: AudioAttributes,
        mediaSourceFactory: DefaultMediaSourceFactory
    ): ExoPlayer {
        // Garantizamos que preloadManager ya fue construido antes de buildExoPlayer si comparten builder;
        // configuramos pausa al final desactivada para reproducción gapless continua.
        val playerBuilder = ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setPauseAtEndOfMediaItems(false)

        return preloadManagerBuilder.buildExoPlayer(playerBuilder)
    }
}

@UnstableApi
fun MediaItem.isVodPreloadable(): Boolean {
    return !localConfiguration?.customCacheKey.isNullOrEmpty()
}
