package com.sonorastream.app.presentation.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.MusicRepository
import com.sonorastream.app.domain.usecase.ToggleFavoriteUseCase
import com.sonorastream.app.media.PlaybackController
import com.sonorastream.app.media.PlaybackState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Estado global del reproductor combinado con el conjunto reactivo de favoritos
 * de Room para mantener sincronizada toda la aplicación en tiempo real.
 */
data class PlayerUiState(
    val playback: PlaybackState = PlaybackState(),
    val favoriteIds: Set<String> = emptySet()
) {
    val currentItem: PlayableItem?
        get() = playback.currentItem

    val isCurrentFavorite: Boolean
        get() = currentItem?.id in favoriteIds
}

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playbackController: PlaybackController,
    private val musicRepository: MusicRepository,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase
) : ViewModel() {

    val uiState: StateFlow<PlayerUiState> = combine(
        playbackController.playbackState,
        musicRepository.observeFavoriteIds()
    ) { playbackState, favoriteIds ->
        PlayerUiState(
            playback = playbackState,
            favoriteIds = favoriteIds
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = PlayerUiState()
    )

    fun playQueue(items: List<PlayableItem>, startIndex: Int) {
        playbackController.playQueue(items = items, startIndex = startIndex)
    }

    fun playItem(item: PlayableItem) {
        playbackController.playItem(item)
    }

    fun togglePlayPause() {
        playbackController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        playbackController.seekTo(positionMs)
    }

    fun skipToNext() {
        playbackController.skipToNext()
    }

    fun skipToPrevious() {
        playbackController.skipToPrevious()
    }

    fun toggleFavorite(item: PlayableItem) {
        viewModelScope.launch {
            toggleFavoriteUseCase(item)
        }
    }

    fun clearPlaybackError() {
        playbackController.clearError()
    }
}
