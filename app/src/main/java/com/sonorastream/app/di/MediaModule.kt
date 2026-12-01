package com.sonorastream.app.di

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.sonorastream.app.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ServiceComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ServiceScoped
import okhttp3.OkHttpClient

/**
 * Módulo Hilt acoplado al ciclo de vida del Service (ServiceComponent).
 * Garantiza que cada instancia de MusicPlaybackService reciba su propio ExoPlayer
 * vivo y que al liberarse en onDestroy() nunca se inyecte un reproductor reciclado.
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

    /**
     * DataSource HTTP basado en OkHttp con soporte de redirecciones cross-protocol
     * (esencial para el HTTP 302 de Audius y streams HTTP/HTTPS de Radio Browser).
     */
    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun provideMediaSourceFactory(
        @ApplicationContext context: Context,
        @MediaHttpClient okHttpClient: OkHttpClient
    ): DefaultMediaSourceFactory {
        val okHttpDataSourceFactory = OkHttpDataSource.Factory(okHttpClient)
            .setUserAgent("SonoraStream/${BuildConfig.VERSION_NAME} (Android; Media3)")

        // DefaultMediaSourceFactory detecta automáticamente MP3, M4A, AAC, OGG y HLS (.m3u8)
        return DefaultMediaSourceFactory(context)
            .setDataSourceFactory(okHttpDataSourceFactory)
    }

    /**
     * Instancia de producción de ExoPlayer configurada para:
     * - Manejo automático de AudioFocus (llamadas entrantes, notificaciones, otras apps).
     * - Pausa automática al desconectar auriculares cableados o Bluetooth (BecomingNoisy).
     * - Bloqueo de Wi-Fi/CPU eficiente para streaming continuo con pantalla bloqueada.
     * - Buffering rápido pensado tanto para VOD como para radios en vivo 24/7.
     */
    @OptIn(UnstableApi::class)
    @Provides
    @ServiceScoped
    fun provideExoPlayer(
        @ApplicationContext context: Context,
        audioAttributes: AudioAttributes,
        mediaSourceFactory: DefaultMediaSourceFactory
    ): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 15_000,
                /* maxBufferMs = */ 50_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000
            )
            .build()

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
    }
}
