package com.sonorastream.app.data.remote.audius

import com.sonorastream.app.data.remote.audius.dto.AudiusTracksResponseDto
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Constantes de conexión para la API abierta de Audius v1.
 */
object AudiusConfig {
    const val BASE_URL = "https://api.audius.co/"
    const val APP_NAME = "SonoraStream"

    val FALLBACK_HOSTS: List<String> = listOf(
        "api.audius.co",
        "discoveryprovider.audius.co",
        "discoveryprovider2.audius.co"
    )

    /**
     * Construye el endpoint directo de audio completo (VOD) consumible por ExoPlayer.
     * Audius responde con HTTP 302 hacia el nodo CDN; ExoPlayer seguirá el redirect.
     */
    fun buildStreamUrl(trackId: String): String {
        return "${BASE_URL}v1/tracks/$trackId/stream?app_name=$APP_NAME"
    }
}

/**
 * Contrato Retrofit para consumo desacoplado de Audius API v1.
 */
interface AudiusApiService {

    @GET("v1/tracks/trending")
    suspend fun getTrendingTracks(
        @Query("limit") limit: Int = 30,
        @Query("time") timeRange: String = "week",
        @Query("app_name") appName: String = AudiusConfig.APP_NAME
    ): AudiusTracksResponseDto

    @GET("v1/tracks/search")
    suspend fun searchTracks(
        @Query("query") query: String,
        @Query("limit") limit: Int = 25,
        @Query("app_name") appName: String = AudiusConfig.APP_NAME
    ): AudiusTracksResponseDto
}
