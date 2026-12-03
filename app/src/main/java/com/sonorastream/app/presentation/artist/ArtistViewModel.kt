package com.sonorastream.app.presentation.artist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.domain.common.AppResult
import com.sonorastream.app.domain.repository.MusicRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ArtistViewModel @Inject constructor(
    private val musicRepository: MusicRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ArtistUiState())
    val uiState: StateFlow<ArtistUiState> = _uiState.asStateFlow()

    private var followJob: Job? = null
    private var loadJob: Job? = null

    fun loadArtist(artistId: String) {
        val cleanId = artistId.trim()
        if (cleanId.isEmpty()) return
        if (_uiState.value.artistId == cleanId && _uiState.value.detail != null) return

        _uiState.update {
            it.copy(
                artistId = cleanId,
                isLoading = true,
                errorMessage = null,
                detail = if (it.artistId == cleanId) it.detail else null
            )
        }

        followJob?.cancel()
        followJob = musicRepository.observeIsFollowingArtist(cleanId)
            .onEach { following ->
                _uiState.update { it.copy(isFollowing = following) }
            }
            .launchIn(viewModelScope)

        fetchArtistDetail(cleanId)
    }

    fun retry() {
        val currentId = _uiState.value.artistId
        if (currentId.isNotBlank()) {
            fetchArtistDetail(currentId)
        }
    }

    fun toggleFollow() {
        val detail = _uiState.value.detail ?: return
        viewModelScope.launch {
            val latestTrackId = detail.tracks.firstOrNull()?.id
            musicRepository.toggleFollowArtist(
                artist = detail.profile,
                latestTrackId = latestTrackId
            )
        }
    }

    private fun fetchArtistDetail(artistId: String) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val result = musicRepository.getArtistDetail(artistId)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            detail = result.data,
                            errorMessage = null
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }
}
