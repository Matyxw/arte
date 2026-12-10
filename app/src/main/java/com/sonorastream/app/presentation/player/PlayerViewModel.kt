package com.sonorastream.app.presentation.player

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.domain.model.AudioPreferences
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.ListenFormat
import com.sonorastream.app.domain.model.LocalPlaylist
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.ThemePolarity
import com.sonorastream.app.domain.repository.DiaryRepository
import com.sonorastream.app.domain.repository.MusicRepository
import com.sonorastream.app.domain.repository.ShelfRepository
import com.sonorastream.app.domain.usecase.ToggleFavoriteUseCase
import com.sonorastream.app.media.PlaybackController
import com.sonorastream.app.media.PlaybackProgress
import com.sonorastream.app.media.PlaybackState
import com.sonorastream.app.presentation.atmosphere.AmbientBleedEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Estado global del reproductor combinado con favoritos de Room,
 * playlists, descargas offline, Atril de Cuatro y preferencias unificadas en DataStore.
 */
@Immutable
data class PlayerUiState(
    val playback: PlaybackState = PlaybackState(),
    val favoriteIds: Set<String> = emptySet(),
    val favorites: List<PlayableItem> = emptyList(),
    val pinnedAtrilIds: Set<String> = emptySet(),
    val pinnedAtrilItems: List<PlayableItem> = emptyList(),
    val audioPreferences: AudioPreferences = AudioPreferences(),
    val playlists: List<LocalPlaylist> = emptyList(),
    val offlineDownloadsById: Map<String, OfflineDownloadItem> = emptyMap()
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
    private val shelfRepository: ShelfRepository,
    private val diaryRepository: DiaryRepository,
    private val toggleFavoriteUseCase: ToggleFavoriteUseCase,
    private val audioPreferencesRepository: AudioPreferencesRepository,
    val ambientBleedEngine: AmbientBleedEngine
) : ViewModel() {

    private val detailItemCache = LinkedHashMap<String, PlayableItem>(96)

    val playbackProgress: StateFlow<PlaybackProgress> = playbackController.playbackProgress

    val uiState: StateFlow<PlayerUiState> = combine(
        playbackController.playbackState,
        musicRepository.observeFavoriteIds(),
        musicRepository.observeFavorites(),
        audioPreferencesRepository.preferences,
        combine(
            shelfRepository.observePlaylists(),
            shelfRepository.observeOfflineDownloads(),
            diaryRepository.observePinnedAtril()
        ) { playlists, downloads, atrilSlots -> Triple(playlists, downloads, atrilSlots) }
    ) { playbackState, favoriteIds, favorites, prefs, extraTriple ->
        val (playlists, downloads, atrilSlots) = extraTriple
        favorites.forEach { detailItemCache[it.id] = it }
        playlists.forEach { playlist ->
            playlist.tracks.forEach { detailItemCache[it.id] = it }
        }
        downloads.forEach { detailItemCache[it.item.id] = it.item }
        atrilSlots.forEach { detailItemCache[it.item.id] = it.item }
        playbackState.currentItem?.let { detailItemCache[it.id] = it }
        playbackState.queueItems.forEach { detailItemCache[it.id] = it }

        val atrilItems = atrilSlots.map { it.item }
        PlayerUiState(
            playback = playbackState,
            favoriteIds = favoriteIds,
            favorites = favorites,
            pinnedAtrilIds = atrilItems.map { it.id }.toSet(),
            pinnedAtrilItems = atrilItems,
            audioPreferences = prefs,
            playlists = playlists,
            offlineDownloadsById = downloads.associateBy { it.item.id }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        initialValue = PlayerUiState()
    )

    fun rememberItemForDetail(item: PlayableItem) {
        detailItemCache[item.id] = item
    }

    fun resolveDetailItem(itemId: String): PlayableItem? {
        return detailItemCache[itemId]
            ?: uiState.value.favorites.firstOrNull { it.id == itemId }
            ?: uiState.value.pinnedAtrilItems.firstOrNull { it.id == itemId }
            ?: uiState.value.offlineDownloadsById[itemId]?.item
            ?: uiState.value.playlists.asSequence().flatMap { it.tracks.asSequence() }.firstOrNull { it.id == itemId }
            ?: uiState.value.playback.queueItems.firstOrNull { it.id == itemId }
            ?: uiState.value.currentItem?.takeIf { it.id == itemId }
    }

    fun togglePinToAtril(item: PlayableItem, onResult: (pinned: Boolean) -> Unit) {
        viewModelScope.launch {
            val currentlyPinned = item.id in uiState.value.pinnedAtrilIds
            if (currentlyPinned) {
                diaryRepository.unpinFromAtril(item.id)
                onResult(false)
            } else {
                diaryRepository.pinToAtril(item)
                onResult(true)
            }
        }
    }

    fun noteListen(
        title: String,
        subtitle: String,
        format: ListenFormat,
        note: String?,
        sourceItem: PlayableItem?,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            diaryRepository.noteManualListen(
                title = title,
                subtitle = subtitle,
                format = format,
                note = note,
                sourceItem = sourceItem
            )
            onSaved()
        }
    }

    fun playQueue(items: List<PlayableItem>, startIndex: Int) {
        playbackController.playQueue(items = items, startIndex = startIndex, respectManualQueue = true)
    }

    fun playItemNow(item: PlayableItem) {
        playbackController.playItemNow(item)
    }

    fun playNext(item: PlayableItem) {
        playbackController.playNext(item)
    }

    fun addToQueue(item: PlayableItem) {
        playbackController.addToQueue(item)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playbackController.moveQueueItem(fromIndex, toIndex)
    }

    fun removeQueueItem(index: Int) {
        playbackController.removeQueueItem(index)
    }

    fun jumpToQueueIndex(index: Int) {
        playbackController.jumpToQueueIndex(index)
    }

    fun confirmPendingReplaceQueue() {
        playbackController.confirmPendingReplaceQueue()
    }

    fun confirmPendingPlayNext() {
        playbackController.confirmPendingPlayNext()
    }

    fun dismissPendingQueueConfirmation() {
        playbackController.dismissPendingQueueConfirmation()
    }

    fun togglePlayPause() {
        playbackController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        playbackController.seekTo(positionMs)
    }

    fun seekBy(deltaMs: Long) {
        playbackController.seekBy(deltaMs)
    }

    fun skipToNext() {
        playbackController.skipToNext()
    }

    fun skipToPrevious() {
        playbackController.skipToPrevious()
    }

    fun toggleShuffle() {
        playbackController.toggleShuffle()
    }

    fun cycleRepeatMode() {
        playbackController.cycleRepeatMode()
    }

    fun toggleFavorite(item: PlayableItem) {
        viewModelScope.launch {
            toggleFavoriteUseCase(item)
        }
    }

    fun enqueueOfflineDownload(item: PlayableItem) {
        shelfRepository.enqueueOfflineDownload(item)
    }

    fun removeOfflineDownload(trackId: String) {
        viewModelScope.launch {
            shelfRepository.removeOfflineDownload(trackId)
        }
    }

    fun addTrackToPlaylist(
        playlistId: String,
        track: PlayableItem,
        onResult: (added: Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val added = shelfRepository.addTrackToPlaylist(playlistId, track)
            onResult(added)
        }
    }

    fun createPlaylistAndAddTrack(
        name: String,
        track: PlayableItem,
        onCreated: (String?) -> Unit
    ) {
        viewModelScope.launch {
            val id = shelfRepository.createPlaylist(name = name, initialTrack = track)
            onCreated(id)
        }
    }

    fun toggleQuickThemePolarity(currentlyDark: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setThemePolarity(
                if (currentlyDark) ThemePolarity.PAPER else ThemePolarity.ROOM
            )
        }
    }

    fun setEbuR128Mode(mode: EbuR128Mode) {
        viewModelScope.launch {
            audioPreferencesRepository.setEbuR128Mode(mode)
        }
    }

    fun setUsbDirectModeOptIn(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setUsbDirectModeOptIn(enabled)
        }
    }

    fun setSeekprintEnabled(enabled: Boolean) {
        viewModelScope.launch {
            audioPreferencesRepository.setSeekprintEnabled(enabled)
        }
    }

    fun clearPlaybackError() {
        playbackController.clearError()
    }
}
