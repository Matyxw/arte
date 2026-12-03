package com.sonorastream.app.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.sonorastream.app.data.local.entity.LocalPlaylistEntity
import com.sonorastream.app.data.local.entity.PlaylistTrackEntity
import kotlinx.coroutines.flow.Flow

data class PlaylistWithTracksRelation(
    @Embedded val playlist: LocalPlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "playlist_id"
    )
    val tracks: List<PlaylistTrackEntity>
)

@Dao
interface PlaylistDao {

    @Transaction
    @Query("SELECT * FROM local_playlists ORDER BY updated_at_epoch_ms DESC")
    fun observePlaylistsWithTracks(): Flow<List<PlaylistWithTracksRelation>>

    @Transaction
    @Query("SELECT * FROM local_playlists ORDER BY updated_at_epoch_ms DESC")
    suspend fun getPlaylistsWithTracksOnce(): List<PlaylistWithTracksRelation>

    @Query("SELECT playlist_id FROM playlist_tracks WHERE track_id = :trackId")
    fun observePlaylistIdsContainingTrack(trackId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylist(playlist: LocalPlaylistEntity)

    @Query("UPDATE local_playlists SET name = :newName, updated_at_epoch_ms = :updatedAt WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: String, newName: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE local_playlists SET updated_at_epoch_ms = :updatedAt WHERE id = :playlistId")
    suspend fun touchPlaylist(playlistId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM local_playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("SELECT COALESCE(MAX(sort_order), -1) FROM playlist_tracks WHERE playlist_id = :playlistId")
    suspend fun getMaxSortOrder(playlistId: String): Int

    @Query("SELECT EXISTS(SELECT 1 FROM playlist_tracks WHERE playlist_id = :playlistId AND track_id = :trackId)")
    suspend fun containsTrack(playlistId: String, trackId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrack(track: PlaylistTrackEntity): Long

    @Query("DELETE FROM playlist_tracks WHERE playlist_id = :playlistId AND track_id = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String)
}
