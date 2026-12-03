package com.sonorastream.app.data.remote.audius

import com.sonorastream.app.data.remote.audius.dto.AudiusPlaylistsResponseDto
import com.sonorastream.app.data.remote.audius.dto.AudiusTracksResponseDto
import com.sonorastream.app.data.remote.audius.dto.AudiusUserDetailResponseDto
import com.sonorastream.app.data.remote.audius.dto.AudiusUsersResponseDto
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Constantes de conexión para la API abierta de Audius v1.
 */
object AudiusConfig {
    const val BASE_URL = "https://api.audius.co/"
    const val APP_NAME = "Cut33"

    val FALLBACK_HOSTS: List<String> = listOf(
        "api.audius.co",
        "discoveryprovider.audius.co",
        "discoveryprovider2.audius.co"
    )

    fun buildStreamUrl(trackId: String): String {
        return "${BASE_URL}v1/tracks/$trackId/stream?app_name=$APP_NAME"
    }
}

/**
 * Contrato Retrofit para consumo real de Audius API v1 (cortes, artistas y álbumes/playlists).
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

    @GET("v1/users/search")
    suspend fun searchUsers(
        @Query("query") query: String,
        @Query("limit") limit: Int = 15,
        @Query("app_name") appName: String = AudiusConfig.APP_NAME
    ): AudiusUsersResponseDto

    @GET("v1/users/{id}")
    suspend fun getUserById(
        @Path("id") userId: String,
        @Query("app_name") appName: String = AudiusConfig.APP_NAME
    ): AudiusUserDetailResponseDto

    @GET("v1/users/{id}/tracks")
    suspend fun getUserTracks(
        @Path("id") userId: String,
        @Query("limit") limit: Int = 35,
        @Query("app_name") appName: String = AudiusConfig.APP_NAME
    ): AudiusTracksResponseDto

    @GET("v1/users/{id}/playlists")
    suspend fun getUserPlaylists(
        @Path("id") userId: String,
        @Query("limit") limit: Int = 20,
        @Query("app_name") appName: String = AudiusConfig.APP_NAME
    ): AudiusPlaylistsResponseDto

    @GET("v1/playlists/{id}/tracks")
    suspend fun getPlaylistTracks(
        @Path("id") playlistId: String,
        @Query("app_name") appName: String = AudiusConfig.APP_NAME
    ): AudiusTracksResponseDto
}
