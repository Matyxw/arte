package com.sonorastream.app.domain.usecase

import android.content.Context
import android.net.Uri
import com.sonorastream.app.data.local.dao.AtrilDao
import com.sonorastream.app.data.local.dao.DiaryDao
import com.sonorastream.app.data.local.dao.FavoriteDao
import com.sonorastream.app.data.local.dao.FollowedArtistDao
import com.sonorastream.app.data.local.dao.OfflineDownloadDao
import com.sonorastream.app.data.local.dao.PlaylistDao
import com.sonorastream.app.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

@Serializable
private data class PortableTrackBackup(
    val id: String,
    val title: String,
    val subtitle: String,
    val streamType: String,
    val streamUrl: String,
    val artworkUrl: String,
    val durationMs: Long? = null,
    val artistId: String? = null,
    val genre: String? = null,
    val releaseDate: String? = null
)

@Serializable
private data class PortablePlaylistBackup(
    val id: String,
    val name: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val tracks: List<PortableTrackBackup>
)

@Serializable
private data class PortableArtistBackup(
    val artistId: String,
    val name: String,
    val handle: String,
    val location: String? = null,
    val isVerified: Boolean = false
)

@Serializable
private data class PortableDiaryEntryBackup(
    val id: String,
    val itemId: String? = null,
    val title: String,
    val subtitle: String,
    val format: String,
    val note: String? = null,
    val isAutoLogged: Boolean = false,
    val isFirstPressing: Boolean = false,
    val firstPressingNumber: Int? = null,
    val loggedAtEpochMs: Long,
    val yearMonth: String
)

@Serializable
private data class PortableAtrilPinBackup(
    val slotIndex: Int,
    val itemId: String,
    val title: String,
    val subtitle: String,
    val pinnedAtEpochMs: Long
)

@Serializable
private data class PortableShelfExport(
    val format: String = "cut33_shelf_v2",
    val exportedAtEpochMs: Long,
    val savedItems: List<PortableTrackBackup>,
    val playlists: List<PortablePlaylistBackup>,
    val followedArtists: List<PortableArtistBackup>,
    val offlineDownloadedTrackIds: List<String>,
    val atrilPins: List<PortableAtrilPinBackup> = emptyList(),
    val diaryEntries: List<PortableDiaryEntryBackup> = emptyList()
)

/**
 * Serializa Tu Estante + Atril + Diario completo a un archivo JSON portable
 * elegido mediante SAF CreateDocument (CUT 33 v7.0 §8.8).
 */
class ExportShelfUseCase @Inject constructor(
    @ApplicationContext private val context: Context,
    private val favoriteDao: FavoriteDao,
    private val playlistDao: PlaylistDao,
    private val followedArtistDao: FollowedArtistDao,
    private val offlineDownloadDao: OfflineDownloadDao,
    private val atrilDao: AtrilDao,
    private val diaryDao: DiaryDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val exportJson = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    suspend operator fun invoke(destinationUri: Uri): Result<Unit> = withContext(ioDispatcher) {
        runCatching {
            val favorites = favoriteDao.observeAllFavorites().first().map { entity ->
                PortableTrackBackup(
                    id = entity.id,
                    title = entity.title,
                    subtitle = entity.subtitle,
                    streamType = entity.streamType,
                    streamUrl = entity.streamUrl,
                    artworkUrl = entity.artworkUrl,
                    durationMs = entity.durationMs,
                    artistId = entity.artistId,
                    genre = entity.genre,
                    releaseDate = entity.releaseDate
                )
            }

            val playlists = playlistDao.getPlaylistsWithTracksOnce().map { rel ->
                PortablePlaylistBackup(
                    id = rel.playlist.id,
                    name = rel.playlist.name,
                    createdAtEpochMs = rel.playlist.createdAtEpochMs,
                    updatedAtEpochMs = rel.playlist.updatedAtEpochMs,
                    tracks = rel.tracks
                        .sortedBy { it.sortOrder }
                        .map { t ->
                            PortableTrackBackup(
                                id = t.trackId,
                                title = t.title,
                                subtitle = t.subtitle,
                                streamType = t.streamType,
                                streamUrl = t.streamUrl,
                                artworkUrl = t.artworkUrl,
                                durationMs = t.durationMs,
                                artistId = t.artistId,
                                genre = t.genre,
                                releaseDate = t.releaseDate
                            )
                        }
                )
            }

            val artists = followedArtistDao.getFollowedArtistsOnce().map { a ->
                PortableArtistBackup(
                    artistId = a.artistId,
                    name = a.name,
                    handle = a.handle,
                    location = a.location,
                    isVerified = a.isVerified
                )
            }

            val downloadedIds = offlineDownloadDao.getCompletedDownloadsOnce().map { it.trackId }

            val atrilPins = atrilDao.getPinnedItemsOnce().map { p ->
                PortableAtrilPinBackup(
                    slotIndex = p.slotIndex,
                    itemId = p.itemId,
                    title = p.title,
                    subtitle = p.subtitle,
                    pinnedAtEpochMs = p.pinnedAtEpochMs
                )
            }

            val diaryEntries = diaryDao.getAllDiaryEntriesOnce().map { d ->
                PortableDiaryEntryBackup(
                    id = d.id,
                    itemId = d.itemId,
                    title = d.title,
                    subtitle = d.subtitle,
                    format = d.format,
                    note = d.note,
                    isAutoLogged = d.isAutoLogged,
                    isFirstPressing = d.isFirstPressing,
                    firstPressingNumber = d.firstPressingNumber,
                    loggedAtEpochMs = d.loggedAtEpochMs,
                    yearMonth = d.yearMonth
                )
            }

            val payload = PortableShelfExport(
                exportedAtEpochMs = System.currentTimeMillis(),
                savedItems = favorites,
                playlists = playlists,
                followedArtists = artists,
                offlineDownloadedTrackIds = downloadedIds,
                atrilPins = atrilPins,
                diaryEntries = diaryEntries
            )

            val jsonString = exportJson.encodeToString(payload)
            context.contentResolver.openOutputStream(destinationUri)?.use { stream ->
                stream.write(jsonString.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Cannot open output stream")
        }
    }
}
