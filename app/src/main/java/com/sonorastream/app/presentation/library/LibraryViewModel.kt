package com.sonorastream.app.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.domain.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Observa en tiempo real el Flow emitido por Room (FavoriteDao), garantizando
 * acceso offline instantáneo y actualización automática al marcar/desmarcar favoritos.
 */
@HiltViewModel
class LibraryViewModel @Inject constructor(
    musicRepository: MusicRepository
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(LibraryFilter.ALL)

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedFilter,
        musicRepository.observeFavorites()
    ) { filter, favorites ->
        LibraryUiState(
            selectedFilter = filter,
            allFavorites = favorites
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = LibraryUiState()
    )

    fun selectFilter(filter: LibraryFilter) {
        selectedFilter.value = filter
    }
}
