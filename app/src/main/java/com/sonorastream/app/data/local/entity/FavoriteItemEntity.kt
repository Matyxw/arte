package com.sonorastream.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Tabla SQLite persistida por Room para almacenar cortes y emisoras en "Tu Estante".
 */
@Entity(tableName = "favorite_items")
data class FavoriteItemEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "subtitle")
    val subtitle: String,

    @ColumnInfo(name = "artwork_url")
    val artworkUrl: String,

    @ColumnInfo(name = "stream_url")
    val streamUrl: String,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Long?,

    /** Almacena el nombre del enum StreamType ("ON_DEMAND_TRACK" o "LIVE_RADIO"). */
    @ColumnInfo(name = "stream_type")
    val streamType: String,

    /** Timestamp de inserción para ordenar los favoritos del más reciente al más antiguo. */
    @ColumnInfo(name = "added_at_epoch_ms")
    val addedAtEpochMs: Long = System.currentTimeMillis(),

    @ColumnInfo(name = "artist_id")
    val artistId: String? = null,

    @ColumnInfo(name = "artist_handle")
    val artistHandle: String? = null,

    @ColumnInfo(name = "genre")
    val genre: String? = null,

    @ColumnInfo(name = "release_date")
    val releaseDate: String? = null,

    @ColumnInfo(name = "description")
    val description: String? = null,

    @ColumnInfo(name = "country")
    val country: String? = null,

    @ColumnInfo(name = "codec")
    val codec: String? = null,

    @ColumnInfo(name = "bitrate_kbps")
    val bitrateKbps: Int? = null
)
