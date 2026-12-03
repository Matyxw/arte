package com.sonorastream.app.domain.repository

import com.sonorastream.app.domain.model.LocalPlaylist
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.PlayableItem
import kotlinx.coroutines.flow.Flow

/**
 * Contrato de dominio para Tu Estante: playlists locales, descargas offline reales y mantenimiento.
 */
interface ShelfRepository {

    fun observePlaylists(): Flow<List<LocalPlaylist>>

    fun observePlaylistIdsContainingTrack(trackId: String): Flow<Set<String>>

    suspend fun createPlaylist(name: String, initialTrack: PlayableItem? = null): String?

    suspend fun renamePlaylist(playlistId: String, newName: String)

    suspend fun deletePlaylist(playlistId: String)

    /**
     * Agrega una pista a la playlist evitando duplicados.
     * Devuelve `true` si fue añadida o `false` si ya estaba incluida.
     */
    suspend fun addTrackToPlaylist(playlistId: String, track: PlayableItem): Boolean

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)

    fun observeOfflineDownloads(): Flow<List<OfflineDownloadItem>>

    fun observeOfflineDownload(trackId: String): Flow<OfflineDownloadItem?>

    fun enqueueOfflineDownload(item: PlayableItem)

    suspend fun removeOfflineDownload(trackId: String)

    suspend fun getOfflineTotalBytes(): Long
}
