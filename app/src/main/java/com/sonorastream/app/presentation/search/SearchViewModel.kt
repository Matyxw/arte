package com.sonorastream.app.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.domain.usecase.SearchCatalogUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * ViewModel del buscador unificado con pipeline reactivo de Flow:
 * debounce(300L) + distinctUntilChanged() + flatMapLatest para evitar llamadas
 * redundantes de red y cancelar automáticamente requests obsoletos mientras el usuario escribe.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchCatalogUseCase: SearchCatalogUseCase
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        queryFlow
            .map { it.trim() }
            .debounce(SEARCH_DEBOUNCE_MS)
            .distinctUntilChanged()
            .flatMapLatest { cleanQuery ->
                flow {
                    if (cleanQuery.isEmpty()) {
                        emit(
                            SearchUiState(
                                query = _uiState.value.query,
                                selectedFilter = _uiState.value.selectedFilter
                            )
                        )
                        return@flow
                    }

                    emit(
                        _uiState.value.copy(
                            isLoading = true,
                            errorMessage = null
                        )
                    )

                    val result = searchCatalogUseCase(cleanQuery)
                    emit(
                        _uiState.value.copy(
                            isLoading = false,
                            hasSearched = true,
                            tracks = result.tracks,
                            radios = result.radios,
                            errorMessage = if (result.hasCompleteFailure) {
                                result.tracksError ?: result.radiosError
                            } else {
                                null
                            }
                        )
                    )
                }
            }
            .onEach { nextState ->
                _uiState.update { current ->
                    nextState.copy(
                        query = current.query,
                        selectedFilter = current.selectedFilter
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        queryFlow.value = newQuery
    }

    fun onSelectFilter(filter: SearchFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun clearQuery() {
        onQueryChange("")
    }

    fun retrySearch() {
        val current = queryFlow.value
        queryFlow.value = ""
        queryFlow.value = current
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 300L
    }
}
