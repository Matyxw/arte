package com.sonorastream.app.presentation.search

import com.sonorastream.app.domain.model.PlayableItem

enum class SearchFilter(val label: String) {
    ALL("Todo"),
    TRACKS("Canciones"),
    RADIOS("Radios en Vivo")
}

/**
 * Estado inmutable del Buscador Unificado.
 */
data class SearchUiState(
    val query: String = "",
    val selectedFilter: SearchFilter = SearchFilter.ALL,
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val tracks: List<PlayableItem> = emptyList(),
    val radios: List<PlayableItem> = emptyList(),
    val errorMessage: String? = null
) {
    val isEmptyResults: Boolean
        get() = hasSearched && !isLoading && tracks.isEmpty() && radios.isEmpty() && errorMessage == null
}
