package com.sonorastream.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * El Atril de Cuatro (CUT 33 v7.0 §7.5 & §8.1):
 * Hasta 4 discos/emisoras en rotación fijados por el oyente para presidir La Sala,
 * Android Auto y el Widget Glance en estado inactivo.
 */
@Entity(
    tableName = "atril_pins",
    indices = [
        Index(value = ["item_id"])
    ]
)
data class AtrilPinEntity(
    @PrimaryKey
    @ColumnInfo(name = "slot_index")
    val slotIndex: Int,

    @ColumnInfo(name = "item_id")
    val itemId: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "subtitle")
    val subtitle: String,

    @ColumnInfo(name = "artwork_url")
    val artworkUrl: String,

    @ColumnInfo(name = "stream_url")
    val streamUrl: String,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Long? = null,

    @ColumnInfo(name = "stream_type")
    val streamType: String,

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
    val bitrateKbps: Int? = null,

    @ColumnInfo(name = "pinned_at_epoch_ms")
    val pinnedAtEpochMs: Long
)
