package com.sonorastream.app.di

import android.content.Context
import com.sonorastream.app.BuildConfig
import com.sonorastream.app.R
import com.sonorastream.app.data.remote.audius.AudiusApiService
import com.sonorastream.app.data.remote.audius.AudiusConfig
import com.sonorastream.app.data.remote.radiobrowser.RadioBrowserApiService
import com.sonorastream.app.data.remote.radiobrowser.RadioBrowserConfig
import com.sonorastream.app.data.remote.radiobrowser.RadioBrowserInterceptor
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AudiusHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class RadioBrowserHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class MediaHttpClient

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private val jsonMediaType = "application/json; charset=UTF8".toMediaType()

    @Provides
    @Singleton
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    @DefaultDispatcher
    fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideLoggingInterceptor(): HttpLoggingInterceptor {
        return HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
    }

    /**
     * Cliente OkHttp exclusivo para Audius con failover automático entre nodos Discovery.
     */
    @Provides
    @Singleton
    @AudiusHttpClient
    fun provideAudiusOkHttpClient(
        @ApplicationContext context: Context,
        loggingInterceptor: HttpLoggingInterceptor
    ): OkHttpClient {
        val audiusFailoverInterceptor = Interceptor { chain ->
            val original = chain.request()
            var lastError: IOException? = null

            for ((idx, host) in AudiusConfig.FALLBACK_HOSTS.withIndex()) {
                val url = original.url.newBuilder()
                    .scheme("https")
                    .host(host)
                    .build()

                val request = original.newBuilder()
                    .url(url)
                    .header("Accept", "application/json")
                    .build()

                try {
                    val response = chain.proceed(request)
                    if (response.isSuccessful || response.code < 500 || idx == AudiusConfig.FALLBACK_HOSTS.lastIndex) {
                        return@Interceptor response
                    }
                    response.close()
                } catch (e: IOException) {
                    lastError = e
                    if (idx == AudiusConfig.FALLBACK_HOSTS.lastIndex) throw e
                }
            }
            throw lastError ?: IOException(
                context.cut33LocalizedContext().getString(R.string.error_audius_connect)
            )
        }

        return OkHttpClient.Builder()
            .addInterceptor(audiusFailoverInterceptor)
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Cliente OkHttp exclusivo para Radio Browser con User-Agent y failover de mirrors.
     */
    @Provides
    @Singleton
    @RadioBrowserHttpClient
    fun provideRadioBrowserOkHttpClient(
        loggingInterceptor: HttpLoggingInterceptor
    ): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor(RadioBrowserInterceptor())
            .addInterceptor(loggingInterceptor)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Cliente OkHttp optimizado para streaming de audio en ExoPlayer:
     * - Failover automático entre nodos Discovery de Audius cuando la URL pertenece a AudiusConfig.FALLBACK_HOSTS.
     * - Mantiene intactas las URLs externas de Radio Browser y las redirecciones hacia CDNs finales.
     * - Soporta redirecciones HTTP <-> HTTPS y reconexión en streams de radio 24/7.
     */
    @Provides
    @Singleton
    @MediaHttpClient
    fun provideMediaOkHttpClient(): OkHttpClient {
        val audiusStreamFailoverInterceptor = Interceptor { chain ->
            val original = chain.request()
            val originalHost = original.url.host
            if (originalHost !in AudiusConfig.FALLBACK_HOSTS) {
                return@Interceptor chain.proceed(original)
            }

            val candidateHosts = buildList {
                add(originalHost)
                AudiusConfig.FALLBACK_HOSTS.forEach { fallbackHost ->
                    if (fallbackHost != originalHost) add(fallbackHost)
                }
            }

            var lastError: IOException? = null
            for ((idx, host) in candidateHosts.withIndex()) {
                val request = if (host == originalHost) {
                    original
                } else {
                    val altUrl = original.url.newBuilder()
                        .scheme("https")
                        .host(host)
                        .build()
                    original.newBuilder()
                        .url(altUrl)
                        .build()
                }

                try {
                    val response = chain.proceed(request)
                    if (response.isSuccessful || response.code < 500 || idx == candidateHosts.lastIndex) {
                        return@Interceptor response
                    }
                    response.close()
                } catch (e: IOException) {
                    lastError = e
                    if (idx == candidateHosts.lastIndex) throw e
                }
            }

            throw lastError ?: IOException("Audius stream failover exhausted")
        }

        return OkHttpClient.Builder()
            .addInterceptor(audiusStreamFailoverInterceptor)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideAudiusApiService(
        @AudiusHttpClient okHttpClient: OkHttpClient,
        json: Json
    ): AudiusApiService {
        return Retrofit.Builder()
            .baseUrl(AudiusConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(AudiusApiService::class.java)
    }

    @Provides
    @Singleton
    fun provideRadioBrowserApiService(
        @RadioBrowserHttpClient okHttpClient: OkHttpClient,
        json: Json
    ): RadioBrowserApiService {
        return Retrofit.Builder()
            .baseUrl(RadioBrowserConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory(jsonMediaType))
            .build()
            .create(RadioBrowserApiService::class.java)
    }
}
