package com.sonorastream.app.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.domain.common.AppResult
import com.sonorastream.app.domain.repository.MusicRepository
import com.sonorastream.app.domain.usecase.SearchCatalogUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel de Catálogo y Búsqueda Humana:
 * - debounce(300L) + flatMapLatest para Audius (cortes + artistas) y RadioBrowser (emisoras).
 * - Historial local de búsquedas recientes en Room.
 * - Exploración soberana por países y culturas (RadioBrowser).
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchCatalogUseCase: SearchCatalogUseCase,
    private val musicRepository: MusicRepository
) : ViewModel() {

    private val queryFlow = MutableStateFlow("")
    private val retryTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var countryJob: Job? = null
    private var lastCountryCode: String? = null

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    init {
        musicRepository.observeRecentSearches()
            .onEach { recents ->
                _uiState.update { it.copy(recentSearches = recents) }
            }
            .launchIn(viewModelScope)

        val debouncedQueryFlow = queryFlow
            .map { it.trim() }
            .debounce { if (it.isEmpty()) 0L else SEARCH_DEBOUNCE_MS }
            .distinctUntilChanged()

        combine(
            debouncedQueryFlow,
            retryTrigger.onStart { emit(Unit) }
        ) { cleanQuery, _ ->
            cleanQuery
        }
            .flatMapLatest { cleanQuery ->
                flow {
                    if (cleanQuery.isEmpty()) {
                        if (_uiState.value.selectedCountryLabel == null) {
                            emit(
                                _uiState.value.copy(
                                    isLoading = false,
                                    hasSearched = false,
                                    tracks = emptyList(),
                                    artists = emptyList(),
                                    radios = emptyList(),
                                    errorMessage = null
                                )
                            )
                        }
                        return@flow
                    }

                    countryJob?.cancel()
                    emit(
                        _uiState.value.copy(
                            selectedCountryLabel = null,
                            isLoading = true,
                            errorMessage = null
                        )
                    )

                    val result = searchCatalogUseCase(cleanQuery)
                    if (result.hasAnyResults) {
                        musicRepository.recordRecentSearch(cleanQuery)
                    }

                    emit(
                        _uiState.value.copy(
                            selectedCountryLabel = null,
                            isLoading = false,
                            hasSearched = true,
                            tracks = result.tracks,
                            artists = result.artists,
                            radios = result.radios,
                            errorMessage = if (result.hasCompleteFailure) {
                                result.tracksError ?: result.artistsError ?: result.radiosError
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
                        selectedFilter = current.selectedFilter,
                        recentSearches = current.recentSearches
                    )
                }
            }
            .launchIn(viewModelScope)
    }

    fun onQueryChange(newQuery: String) {
        lastCountryCode = null
        countryJob?.cancel()
        _uiState.update {
            it.copy(
                query = newQuery,
                selectedCountryLabel = null
            )
        }
        queryFlow.value = newQuery
    }

    fun selectCountryDoor(countryCode: String, countryLabel: String) {
        lastCountryCode = countryCode
        countryJob?.cancel()
        queryFlow.value = ""
        _uiState.update {
            it.copy(
                query = "",
                selectedCountryLabel = countryLabel,
                selectedFilter = SearchFilter.RADIOS,
                isLoading = true,
                hasSearched = false,
                tracks = emptyList(),
                artists = emptyList(),
                radios = emptyList(),
                errorMessage = null
            )
        }
        countryJob = viewModelScope.launch {
            when (val res = musicRepository.getTopRadioStations(countryCode = countryCode, limit = 40)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            hasSearched = true,
                            radios = res.data,
                            errorMessage = null
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            hasSearched = true,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun onSelectFilter(filter: SearchFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun clearQuery() {
        lastCountryCode = null
        countryJob?.cancel()
        _uiState.update {
            it.copy(
                query = "",
                selectedCountryLabel = null,
                selectedFilter = SearchFilter.ALL,
                isLoading = false,
                hasSearched = false,
                tracks = emptyList(),
                artists = emptyList(),
                radios = emptyList(),
                errorMessage = null
            )
        }
        queryFlow.value = ""
    }

    fun deleteRecentSearch(query: String) {
        viewModelScope.launch {
            musicRepository.deleteRecentSearch(query)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            musicRepository.clearRecentSearches()
        }
    }

    fun retrySearch() {
        val countryCode = lastCountryCode
        val countryLabel = _uiState.value.selectedCountryLabel
        if (countryCode != null && countryLabel != null) {
            selectCountryDoor(countryCode, countryLabel)
        } else if (queryFlow.value.isNotBlank()) {
            retryTrigger.tryEmit(Unit)
        }
    }

    companion object {
        private const val SEARCH_DEBOUNCE_MS = 300L
    }
}
