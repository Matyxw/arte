package com.sonorastream.app.data.remote.audius.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Contenedor estándar de respuesta de Audius API v1.
 */
@Serializable
data class AudiusTracksResponseDto(
    @SerialName("data")
    val data: List<AudiusTrackDto> = emptyList()
)

/**
 * Representación remota de un track completo en Audius API v1.
 */
@Serializable
data class AudiusTrackDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("title")
    val title: String = "",
    @SerialName("duration")
    val durationSeconds: Long? = null,
    @SerialName("genre")
    val genre: String? = null,
    @SerialName("artwork")
    val artwork: AudiusArtworkDto? = null,
    @SerialName("user")
    val user: AudiusUserDto? = null,
    @SerialName("is_streamable")
    val isStreamable: Boolean = true
)

/**
 * Resoluciones disponibles de la portada del track en Audius.
 */
@Serializable
data class AudiusArtworkDto(
    @SerialName("150x150")
    val small: String? = null,
    @SerialName("480x480")
    val medium: String? = null,
    @SerialName("1000x1000")
    val large: String? = null
)

/**
 * Metadata mínima del artista creador en Audius.
 */
@Serializable
data class AudiusUserDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("handle")
    val handle: String = ""
)
