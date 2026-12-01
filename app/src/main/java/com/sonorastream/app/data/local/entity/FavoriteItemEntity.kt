package com.sonorastream.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Tabla SQLite persistida por Room para almacenar "Tus Me Gusta"
 * (tanto canciones completas de Audius como radios en vivo).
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
    val addedAtEpochMs: Long = System.currentTimeMillis()
)
