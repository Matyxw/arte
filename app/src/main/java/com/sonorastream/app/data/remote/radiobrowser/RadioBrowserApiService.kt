package com.sonorastream.app.data.remote.radiobrowser

import com.sonorastream.app.data.remote.radiobrowser.dto.RadioStationDto
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Constantes base para Radio Browser API.
 */
object RadioBrowserConfig {
    const val BASE_URL = "https://de1.api.radio-browser.info/"
}

/**
 * Contrato Retrofit para descubrir y buscar radios mundiales 24/7.
 * Todas las consultas filtran emisoras caídas (`hidebroken=true`).
 */
interface RadioBrowserApiService {

    @GET("json/stations/search")
    suspend fun getTopStationsByCountry(
        @Query("countrycode") countryCode: String,
        @Query("hidebroken") hideBroken: Boolean = true,
        @Query("order") order: String = "clickcount",
        @Query("reverse") reverse: Boolean = true,
        @Query("limit") limit: Int = 40
    ): List<RadioStationDto>

    @GET("json/stations/search")
    suspend fun searchStationsByName(
        @Query("name") name: String,
        @Query("hidebroken") hideBroken: Boolean = true,
        @Query("order") order: String = "clickcount",
        @Query("reverse") reverse: Boolean = true,
        @Query("limit") limit: Int = 30
    ): List<RadioStationDto>

    @GET("json/stations/search")
    suspend fun searchStationsByTag(
        @Query("tag") tag: String,
        @Query("hidebroken") hideBroken: Boolean = true,
        @Query("order") order: String = "clickcount",
        @Query("reverse") reverse: Boolean = true,
        @Query("limit") limit: Int = 25
    ): List<RadioStationDto>
}
