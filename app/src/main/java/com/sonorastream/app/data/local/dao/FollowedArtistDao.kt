package com.sonorastream.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sonorastream.app.data.local.entity.FollowedArtistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FollowedArtistDao {

    @Query("SELECT * FROM followed_artists ORDER BY followed_at_epoch_ms DESC")
    fun observeFollowedArtists(): Flow<List<FollowedArtistEntity>>

    @Query("SELECT * FROM followed_artists ORDER BY followed_at_epoch_ms DESC")
    suspend fun getFollowedArtistsOnce(): List<FollowedArtistEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM followed_artists WHERE artist_id = :artistId)")
    fun observeIsFollowing(artistId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM followed_artists WHERE artist_id = :artistId)")
    suspend fun isFollowing(artistId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFollowedArtist(artist: FollowedArtistEntity)

    @Query("UPDATE followed_artists SET latest_known_track_id = :trackId WHERE artist_id = :artistId")
    suspend fun updateLatestKnownTrackId(artistId: String, trackId: String)

    @Query("DELETE FROM followed_artists WHERE artist_id = :artistId")
    suspend fun unfollowArtist(artistId: String)
}
