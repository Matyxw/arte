package com.sonorastream.app.data.remote.audius.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AudiusTracksResponseDto(
    @SerialName("data")
    val data: List<AudiusTrackDto> = emptyList()
)

@Serializable
data class AudiusUsersResponseDto(
    @SerialName("data")
    val data: List<AudiusUserDto> = emptyList()
)

@Serializable
data class AudiusUserDetailResponseDto(
    @SerialName("data")
    val data: AudiusUserDto? = null
)

@Serializable
data class AudiusPlaylistsResponseDto(
    @SerialName("data")
    val data: List<AudiusPlaylistDto> = emptyList()
)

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
    @SerialName("mood")
    val mood: String? = null,
    @SerialName("description")
    val description: String? = null,
    @SerialName("release_date")
    val releaseDate: String? = null,
    @SerialName("tags")
    val tags: String? = null,
    @SerialName("permalink")
    val permalink: String? = null,
    @SerialName("artwork")
    val artwork: AudiusArtworkDto? = null,
    @SerialName("user")
    val user: AudiusUserDto? = null,
    @SerialName("is_streamable")
    val isStreamable: Boolean = true
)

@Serializable
data class AudiusArtworkDto(
    @SerialName("150x150")
    val small: String? = null,
    @SerialName("480x480")
    val medium: String? = null,
    @SerialName("1000x1000")
    val large: String? = null
)

@Serializable
data class AudiusCoverPhotoDto(
    @SerialName("640x")
    val small: String? = null,
    @SerialName("2000x")
    val large: String? = null
)

@Serializable
data class AudiusUserDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("name")
    val name: String = "",
    @SerialName("handle")
    val handle: String = "",
    @SerialName("bio")
    val bio: String? = null,
    @SerialName("location")
    val location: String? = null,
    @SerialName("is_verified")
    val isVerified: Boolean = false,
    @SerialName("profile_picture")
    val profilePicture: AudiusArtworkDto? = null,
    @SerialName("cover_photo")
    val coverPhoto: AudiusCoverPhotoDto? = null
)

@Serializable
data class AudiusPlaylistContentRefDto(
    @SerialName("track_id")
    val trackId: String = "",
    @SerialName("metadata_time")
    val metadataTime: Long? = null
)

@Serializable
data class AudiusPlaylistDto(
    @SerialName("id")
    val id: String = "",
    @SerialName("playlist_name")
    val playlistName: String = "",
    @SerialName("is_album")
    val isAlbum: Boolean = false,
    @SerialName("artwork")
    val artwork: AudiusArtworkDto? = null,
    @SerialName("tracks")
    val tracks: List<AudiusTrackDto> = emptyList(),
    @SerialName("playlist_contents")
    val playlistContents: List<AudiusPlaylistContentRefDto> = emptyList(),
    @SerialName("release_date")
    val releaseDate: String? = null,
    @SerialName("user")
    val user: AudiusUserDto? = null
)
