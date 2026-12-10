package com.sonorastream.app.presentation.artist

import androidx.compose.runtime.Immutable
import com.sonorastream.app.domain.model.ArtistDetail

@Immutable
data class ArtistUiState(
    val artistId: String = "",
    val isLoading: Boolean = true,
    val detail: ArtistDetail? = null,
    val isFollowing: Boolean = false,
    val errorMessage: String? = null
)
