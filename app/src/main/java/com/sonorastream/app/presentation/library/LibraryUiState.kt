package com.sonorastream.app.presentation.library

import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType

enum class LibraryFilter(val label: String) {
    ALL("Todo"),
    TRACKS("Canciones"),
    RADIOS("Radios en Vivo")
}

/**
 * Estado inmutable de la Biblioteca local ("Tus Me Gusta" persistido en Room).
 */
data class LibraryUiState(
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val allFavorites: List<PlayableItem> = emptyList()
) {
    val visibleFavorites: List<PlayableItem>
        get() = when (selectedFilter) {
            LibraryFilter.ALL -> allFavorites
            LibraryFilter.TRACKS -> allFavorites.filter { it.type == StreamType.ON_DEMAND_TRACK }
            LibraryFilter.RADIOS -> allFavorites.filter { it.type == StreamType.LIVE_RADIO }
        }
}
