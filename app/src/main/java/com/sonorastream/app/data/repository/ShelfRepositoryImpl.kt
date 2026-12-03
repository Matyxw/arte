package com.sonorastream.app.data.repository

import com.sonorastream.app.data.local.dao.PlaylistDao
import com.sonorastream.app.data.local.entity.LocalPlaylistEntity
import com.sonorastream.app.data.mapper.toDomain
import com.sonorastream.app.data.mapper.toPlaylistTrackEntity
import com.sonorastream.app.data.offline.OfflineDownloadManager
import com.sonorastream.app.di.IoDispatcher
import com.sonorastream.app.domain.model.LocalPlaylist
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.repository.ShelfRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShelfRepositoryImpl @Inject constructor(
    private val playlistDao: PlaylistDao,
    private val offlineDownloadManager: OfflineDownloadManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : ShelfRepository {

    override fun observePlaylists(): Flow<List<LocalPlaylist>> {
        return playlistDao.observePlaylistsWithTracks().map { relations ->
            relations.map { rel ->
                LocalPlaylist(
                    id = rel.playlist.id,
                    name = rel.playlist.name,
                    tracks = rel.tracks
                        .sortedBy { it.sortOrder }
                        .map { it.toDomain() },
                    createdAtEpochMs = rel.playlist.createdAtEpochMs,
                    updatedAtEpochMs = rel.playlist.updatedAtEpochMs
                )
            }
        }
    }

    override fun observePlaylistIdsContainingTrack(trackId: String): Flow<Set<String>> {
        return playlistDao.observePlaylistIdsContainingTrack(trackId).map { it.toHashSet() }
    }

    override suspend fun createPlaylist(name: String, initialTrack: PlayableItem?): String? =
        withContext(ioDispatcher) {
            val cleanName = name.trim()
            if (cleanName.isEmpty()) return@withContext null

            val now = System.currentTimeMillis()
            val playlistId = "pl_${UUID.randomUUID()}"
            playlistDao.upsertPlaylist(
                LocalPlaylistEntity(
                    id = playlistId,
                    name = cleanName,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            )
            if (initialTrack != null) {
                playlistDao.insertPlaylistTrack(
                    initialTrack.toPlaylistTrackEntity(
                        playlistId = playlistId,
                        sortOrder = 0,
                        addedAtEpochMs = now
                    )
                )
            }
            playlistId
        }

    override suspend fun renamePlaylist(playlistId: String, newName: String) =
        withContext(ioDispatcher) {
            val cleanName = newName.trim()
            if (cleanName.isEmpty()) return@withContext
            playlistDao.renamePlaylist(playlistId = playlistId, newName = cleanName)
        }

    override suspend fun deletePlaylist(playlistId: String) = withContext(ioDispatcher) {
        playlistDao.deletePlaylist(playlistId)
    }

    override suspend fun addTrackToPlaylist(playlistId: String, track: PlayableItem): Boolean =
        withContext(ioDispatcher) {
            if (playlistDao.containsTrack(playlistId, track.id)) {
                return@withContext false
            }
            val nextOrder = playlistDao.getMaxSortOrder(playlistId) + 1
            val inserted = playlistDao.insertPlaylistTrack(
                track.toPlaylistTrackEntity(
                    playlistId = playlistId,
                    sortOrder = nextOrder
                )
            )
            if (inserted != -1L) {
                playlistDao.touchPlaylist(playlistId)
                true
            } else {
                false
            }
        }

    override suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) =
        withContext(ioDispatcher) {
            playlistDao.removeTrackFromPlaylist(playlistId = playlistId, trackId = trackId)
            playlistDao.touchPlaylist(playlistId)
        }

    override fun observeOfflineDownloads(): Flow<List<OfflineDownloadItem>> {
        return offlineDownloadManager.observeAllDownloads()
    }

    override fun observeOfflineDownload(trackId: String): Flow<OfflineDownloadItem?> {
        return offlineDownloadManager.observeDownload(trackId)
    }

    override fun enqueueOfflineDownload(item: PlayableItem) {
        offlineDownloadManager.enqueueDownload(item)
    }

    override suspend fun removeOfflineDownload(trackId: String) {
        offlineDownloadManager.removeDownload(trackId)
    }

    override suspend fun getOfflineTotalBytes(): Long {
        return offlineDownloadManager.getTotalOfflineBytes()
    }
}
