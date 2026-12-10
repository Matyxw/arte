package com.sonorastream.app.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class ArtistProfile(
    val id: String,
    val name: String,
    val handle: String,
    val bio: String? = null,
    val location: String? = null,
    val isVerified: Boolean = false,
    val avatarUrl: String = "",
    val coverPhotoUrl: String = ""
)

@Immutable
data class ArtistCollection(
    val id: String,
    val title: String,
    val isAlbum: Boolean,
    val artworkUrl: String,
    val trackCount: Int,
    val tracks: List<PlayableItem> = emptyList(),
    val releaseDate: String? = null
)

@Immutable
data class ArtistDetail(
    val profile: ArtistProfile,
    val tracks: List<PlayableItem>,
    val collections: List<ArtistCollection>
)
