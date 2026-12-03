package com.sonorastream.app.presentation.artist

import com.sonorastream.app.domain.model.ArtistDetail

data class ArtistUiState(
    val artistId: String = "",
    val isLoading: Boolean = true,
    val detail: ArtistDetail? = null,
    val isFollowing: Boolean = false,
    val errorMessage: String? = null
)
