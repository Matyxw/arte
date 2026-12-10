package com.sonorastream.app.presentation.search

import androidx.compose.runtime.Immutable
import com.sonorastream.app.domain.model.ArtistProfile
import com.sonorastream.app.domain.model.PlayableItem

enum class SearchFilter {
    ALL,
    TRACKS,
    ARTISTS,
    RADIOS
}

/**
 * Estado inmutable del Catálogo y Buscador Humano.
 */
@Immutable
data class SearchUiState(
    val query: String = "",
    val selectedFilter: SearchFilter = SearchFilter.ALL,
    val selectedCountryLabel: String? = null,
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val tracks: List<PlayableItem> = emptyList(),
    val artists: List<ArtistProfile> = emptyList(),
    val radios: List<PlayableItem> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val errorMessage: String? = null
) {
    val isShowingResults: Boolean
        get() = query.isNotBlank() || selectedCountryLabel != null

    val isEmptyResults: Boolean
        get() = hasSearched &&
            !isLoading &&
            tracks.isEmpty() &&
            artists.isEmpty() &&
            radios.isEmpty() &&
            errorMessage == null
}
