package com.sonorastream.app.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.domain.common.AppResult
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.DiaryRepository
import com.sonorastream.app.domain.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val musicRepository: MusicRepository,
    private val diaryRepository: DiaryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var tracksJob: Job? = null
    private var radiosJob: Job? = null

    init {
        viewModelScope.launch {
            musicRepository.observeFavorites().collect { favorites ->
                _uiState.update { it.copy(favorites = favorites) }
            }
        }
        viewModelScope.launch {
            diaryRepository.observePinnedAtril().collect { slots ->
                _uiState.update {
                    it.copy(
                        pinnedAtrilSlots = slots,
                        pinnedAtrilIds = slots.map { s -> s.item.id }.toSet()
                    )
                }
            }
        }
        loadTrendingTracks()
        loadTopRadios(countryCode = _uiState.value.selectedCountryCode)
    }

    fun unpinFromAtril(itemId: String) {
        viewModelScope.launch {
            diaryRepository.unpinFromAtril(itemId)
        }
    }

    fun pinToAtril(item: PlayableItem) {
        viewModelScope.launch {
            diaryRepository.pinToAtril(item)
        }
    }

    fun selectTab(tab: HomeTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun selectRadioCountry(countryCode: String) {
        if (_uiState.value.selectedCountryCode == countryCode && _uiState.value.radios.isNotEmpty()) {
            return
        }
        _uiState.update { it.copy(selectedCountryCode = countryCode) }
        loadTopRadios(countryCode = countryCode)
    }

    fun refreshCurrentTab() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            when (_uiState.value.selectedTab) {
                HomeTab.TRACKS -> fetchTracksInternal(showFullLoader = false)
                HomeTab.RADIOS -> fetchRadiosInternal(
                    countryCode = _uiState.value.selectedCountryCode,
                    showFullLoader = false
                )
            }
            _uiState.update { it.copy(isRefreshing = false) }
        }
    }

    fun loadTrendingTracks() {
        tracksJob?.cancel()
        tracksJob = viewModelScope.launch {
            fetchTracksInternal(showFullLoader = true)
        }
    }

    fun loadTopRadios(countryCode: String = _uiState.value.selectedCountryCode) {
        radiosJob?.cancel()
        radiosJob = viewModelScope.launch {
            fetchRadiosInternal(countryCode = countryCode, showFullLoader = true)
        }
    }

    private suspend fun fetchTracksInternal(showFullLoader: Boolean) {
        if (showFullLoader) {
            _uiState.update { it.copy(isLoadingTracks = true, tracksError = null) }
        }

        when (val result = musicRepository.getTrendingTracks(limit = 30)) {
            is AppResult.Success -> {
                _uiState.update {
                    it.copy(
                        tracks = result.data,
                        isLoadingTracks = false,
                        tracksError = null
                    )
                }
            }
            is AppResult.Error -> {
                _uiState.update {
                    it.copy(
                        isLoadingTracks = false,
                        tracksError = result.message
                    )
                }
            }
        }
    }

    private suspend fun fetchRadiosInternal(countryCode: String, showFullLoader: Boolean) {
        if (showFullLoader) {
            _uiState.update { it.copy(isLoadingRadios = true, radiosError = null) }
        }

        when (val result = musicRepository.getTopRadioStations(countryCode = countryCode, limit = 40)) {
            is AppResult.Success -> {
                _uiState.update {
                    it.copy(
                        radios = result.data,
                        isLoadingRadios = false,
                        radiosError = null
                    )
                }
            }
            is AppResult.Error -> {
                _uiState.update {
                    it.copy(
                        isLoadingRadios = false,
                        radiosError = result.message
                    )
                }
            }
        }
    }
}
