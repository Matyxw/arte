package com.sonorastream.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Capa 2 del Diario de Escucha (CUT 33 v7.0 §7.2 & §8.6):
 * Almacena tanto asientos automáticos (ventana móvil 24h / >=70% Edición Canónica)
 * como anotaciones manuales (Digital, Vinilo, CD, En vivo) con timbre Primera Tirada.
 */
@Entity(
    tableName = "diary_entries",
    indices = [
        Index(value = ["item_id"]),
        Index(value = ["canonical_key"]),
        Index(value = ["logged_at_epoch_ms"]),
        Index(value = ["year_month"])
    ]
)
data class DiaryEntryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "item_id")
    val itemId: String? = null,

    @ColumnInfo(name = "canonical_key")
    val canonicalKey: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "subtitle")
    val subtitle: String,

    @ColumnInfo(name = "artwork_url")
    val artworkUrl: String,

    @ColumnInfo(name = "stream_url")
    val streamUrl: String? = null,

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

    @ColumnInfo(name = "codec")
    val codec: String? = null,

    @ColumnInfo(name = "bitrate_kbps")
    val bitrateKbps: Int? = null,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Long? = null,

    @ColumnInfo(name = "format")
    val format: String,

    @ColumnInfo(name = "note")
    val note: String? = null,

    @ColumnInfo(name = "is_auto_logged")
    val isAutoLogged: Boolean = false,

    @ColumnInfo(name = "is_first_pressing")
    val isFirstPressing: Boolean = false,

    @ColumnInfo(name = "first_pressing_number")
    val firstPressingNumber: Int? = null,

    @ColumnInfo(name = "logged_at_epoch_ms")
    val loggedAtEpochMs: Long,

    @ColumnInfo(name = "year_month")
    val yearMonth: String
)
