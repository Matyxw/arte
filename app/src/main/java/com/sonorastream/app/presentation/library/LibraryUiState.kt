package com.sonorastream.app.presentation.library

import androidx.compose.runtime.Immutable
import com.sonorastream.app.domain.model.ArtistProfile
import com.sonorastream.app.domain.model.LocalPlaylist
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.PlaylistSortOrder
import com.sonorastream.app.domain.model.ShelfViewMode
import com.sonorastream.app.domain.model.StreamType
import java.util.Locale

enum class LibraryTab {
    CUTS,
    RADIOS,
    PLAYLISTS,
    DOWNLOADS
}

/**
 * Estado inmutable de Tu Estante (CUT 33 v7.0 Fase 3):
 * Cortes Guardados, Emisoras, Playlists locales, Descargas offline, Artistas Seguidos
 * y selector dual de vista Portadas / Lomos.
 */
@Immutable
data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.CUTS,
    val viewMode: ShelfViewMode = ShelfViewMode.COVERS,
    val allFavorites: List<PlayableItem> = emptyList(),
    val playlists: List<LocalPlaylist> = emptyList(),
    val downloads: List<OfflineDownloadItem> = emptyList(),
    val followedArtists: List<ArtistProfile> = emptyList(),
    val selectedPlaylistId: String? = null,
    val playlistSearchQuery: String = "",
    val playlistSortOrder: PlaylistSortOrder = PlaylistSortOrder.RECENT
) {
    val savedCuts: List<PlayableItem>
        get() = allFavorites.filter { it.type == StreamType.ON_DEMAND_TRACK }

    val savedRadios: List<PlayableItem>
        get() = allFavorites.filter { it.type == StreamType.LIVE_RADIO }

    val activePlaylist: LocalPlaylist?
        get() = selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }

    fun filteredSortedPlaylistTracks(locale: Locale): List<PlayableItem> {
        val tracks = activePlaylist?.tracks.orEmpty()
        val query = playlistSearchQuery.trim().lowercase(locale)
        val filtered = if (query.isEmpty()) {
            tracks
        } else {
            tracks.filter {
                it.title.lowercase(locale).contains(query) ||
                    it.subtitle.lowercase(locale).contains(query)
            }
        }
        return when (playlistSortOrder) {
            PlaylistSortOrder.RECENT -> filtered
            PlaylistSortOrder.TITLE -> filtered.sortedBy { it.title.lowercase(locale) }
            PlaylistSortOrder.ARTIST -> filtered.sortedBy { it.subtitle.lowercase(locale) }
            PlaylistSortOrder.DURATION -> filtered.sortedByDescending { it.durationMs ?: 0L }
        }
    }
}
