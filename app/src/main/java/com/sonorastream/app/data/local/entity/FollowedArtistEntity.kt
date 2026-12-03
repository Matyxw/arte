package com.sonorastream.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "followed_artists")
data class FollowedArtistEntity(
    @PrimaryKey
    @ColumnInfo(name = "artist_id")
    val artistId: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "handle")
    val handle: String,

    @ColumnInfo(name = "location")
    val location: String? = null,

    @ColumnInfo(name = "bio")
    val bio: String? = null,

    @ColumnInfo(name = "avatar_url")
    val avatarUrl: String = "",

    @ColumnInfo(name = "is_verified")
    val isVerified: Boolean = false,

    @ColumnInfo(name = "latest_known_track_id")
    val latestKnownTrackId: String? = null,

    @ColumnInfo(name = "followed_at_epoch_ms")
    val followedAtEpochMs: Long = System.currentTimeMillis()
)
