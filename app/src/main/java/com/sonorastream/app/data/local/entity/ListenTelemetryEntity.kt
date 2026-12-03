package com.sonorastream.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Capa 1 de telemetría local de escucha (CUT 33 v7.0 §7.2):
 * Registra una sesión única de escucha sin duplicar por pausas o reanudaciones.
 * Para VOD (>30s): verificada al alcanzar >= min(50% de duración, 4 min).
 * Para Radio en vivo: verificada al superar >= 5 min continuos.
 */
@Entity(
    tableName = "listen_telemetry",
    indices = [
        Index(value = ["item_id"]),
        Index(value = ["album_key"]),
        Index(value = ["updated_at_epoch_ms"])
    ]
)
data class ListenTelemetryEntity(
    @PrimaryKey
    @ColumnInfo(name = "session_key")
    val sessionKey: String,

    @ColumnInfo(name = "item_id")
    val itemId: String,

    @ColumnInfo(name = "album_key")
    val albumKey: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "subtitle")
    val subtitle: String,

    @ColumnInfo(name = "artwork_url")
    val artworkUrl: String,

    @ColumnInfo(name = "stream_url")
    val streamUrl: String,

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

    @ColumnInfo(name = "listened_ms")
    val listenedMs: Long = 0L,

    @ColumnInfo(name = "is_verified_listen")
    val isVerifiedListen: Boolean = false,

    @ColumnInfo(name = "started_at_epoch_ms")
    val startedAtEpochMs: Long,

    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long
)
