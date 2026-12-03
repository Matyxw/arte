package com.sonorastream.app.presentation.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.domain.model.PlaylistSortOrder
import com.sonorastream.app.domain.model.ShelfViewMode
import com.sonorastream.app.domain.repository.MusicRepository
import com.sonorastream.app.domain.repository.ShelfRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel de Tu Estante:
 * Combina en tiempo real Room Favoritos, Playlists locales, Descargas offline reales
 * y Artistas Seguidos con estado local de pestaña, vista Portadas/Lomos y filtros.
 */
@HiltViewModel
class LibraryViewModel @Inject constructor(
    musicRepository: MusicRepository,
    private val shelfRepository: ShelfRepository
) : ViewModel() {

    private val selectedTab = MutableStateFlow(LibraryTab.CUTS)
    private val viewMode = MutableStateFlow(ShelfViewMode.COVERS)
    private val selectedPlaylistId = MutableStateFlow<String?>(null)
    private val playlistSearchQuery = MutableStateFlow("")
    private val playlistSortOrder = MutableStateFlow(PlaylistSortOrder.RECENT)

    private val uiControlsFlow = combine(
        selectedTab,
        viewMode,
        selectedPlaylistId,
        playlistSearchQuery,
        playlistSortOrder
    ) { tab, mode, playlistId, query, sort ->
        UiControls(tab, mode, playlistId, query, sort)
    }

    private val dataFlow = combine(
        musicRepository.observeFavorites(),
        shelfRepository.observePlaylists(),
        shelfRepository.observeOfflineDownloads(),
        musicRepository.observeFollowedArtists()
    ) { favorites, playlists, downloads, artists ->
        ShelfData(favorites, playlists, downloads, artists)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        uiControlsFlow,
        dataFlow
    ) { controls, data ->
        val validPlaylistId = controls.playlistId?.takeIf { id ->
            data.playlists.any { it.id == id }
        }
        LibraryUiState(
            selectedTab = controls.tab,
            viewMode = controls.viewMode,
            allFavorites = data.favorites,
            playlists = data.playlists,
            downloads = data.downloads,
            followedArtists = data.artists,
            selectedPlaylistId = validPlaylistId,
            playlistSearchQuery = controls.playlistQuery,
            playlistSortOrder = controls.sortOrder
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = LibraryUiState()
    )

    fun selectTab(tab: LibraryTab) {
        selectedTab.value = tab
    }

    fun toggleViewMode() {
        viewMode.value = if (viewMode.value == ShelfViewMode.COVERS) {
            ShelfViewMode.SPINES
        } else {
            ShelfViewMode.COVERS
        }
    }

    fun openPlaylistDetail(playlistId: String) {
        selectedPlaylistId.value = playlistId
        playlistSearchQuery.value = ""
    }

    fun closePlaylistDetail() {
        selectedPlaylistId.value = null
        playlistSearchQuery.value = ""
    }

    fun updatePlaylistSearchQuery(query: String) {
        playlistSearchQuery.value = query
    }

    fun cyclePlaylistSortOrder() {
        val values = PlaylistSortOrder.entries
        val nextIndex = (playlistSortOrder.value.ordinal + 1) % values.size
        playlistSortOrder.value = values[nextIndex]
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            shelfRepository.createPlaylist(name = name, initialTrack = null)
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        viewModelScope.launch {
            shelfRepository.renamePlaylist(playlistId, newName)
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            shelfRepository.deletePlaylist(playlistId)
            if (selectedPlaylistId.value == playlistId) {
                selectedPlaylistId.value = null
            }
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            shelfRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun removeOfflineDownload(trackId: String) {
        viewModelScope.launch {
            shelfRepository.removeOfflineDownload(trackId)
        }
    }

    private data class UiControls(
        val tab: LibraryTab,
        val viewMode: ShelfViewMode,
        val playlistId: String?,
        val playlistQuery: String,
        val sortOrder: PlaylistSortOrder
    )

    private data class ShelfData(
        val favorites: List<com.sonorastream.app.domain.model.PlayableItem>,
        val playlists: List<com.sonorastream.app.domain.model.LocalPlaylist>,
        val downloads: List<com.sonorastream.app.domain.model.OfflineDownloadItem>,
        val artists: List<com.sonorastream.app.domain.model.ArtistProfile>
    )
}
