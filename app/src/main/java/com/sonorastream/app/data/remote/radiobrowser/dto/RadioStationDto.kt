package com.sonorastream.app.data.remote.radiobrowser.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO de una emisora de radio en vivo proveniente de Radio Browser API.
 * Priorizamos `url_resolved` (resuelve playlists .m3u/.pls y redirecciones)
 * y `stationuuid` (identificador estable entre todos los mirrors del cluster).
 */
@Serializable
data class RadioStationDto(
    @SerialName("stationuuid")
    val stationUuid: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("url")
    val url: String = "",
    @SerialName("url_resolved")
    val urlResolved: String = "",
    @SerialName("favicon")
    val favicon: String = "",
    @SerialName("tags")
    val tags: String = "",
    @SerialName("country")
    val country: String = "",
    @SerialName("countrycode")
    val countryCode: String = "",
    @SerialName("codec")
    val codec: String = "",
    @SerialName("bitrate")
    val bitrate: Int = 0,
    @SerialName("lastcheckok")
    val lastCheckOk: Int = 1,
    @SerialName("clickcount")
    val clickCount: Int = 0,
    @SerialName("homepage")
    val homepage: String = "",
    @SerialName("language")
    val language: String = ""
)
