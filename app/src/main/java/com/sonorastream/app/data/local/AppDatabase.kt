package com.sonorastream.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sonorastream.app.data.local.dao.AtrilDao
import com.sonorastream.app.data.local.dao.DiaryDao
import com.sonorastream.app.data.local.dao.FavoriteDao
import com.sonorastream.app.data.local.dao.FollowedArtistDao
import com.sonorastream.app.data.local.dao.OfflineDownloadDao
import com.sonorastream.app.data.local.dao.PlaylistDao
import com.sonorastream.app.data.local.dao.RecentSearchDao
import com.sonorastream.app.data.local.entity.AtrilPinEntity
import com.sonorastream.app.data.local.entity.DiaryEntryEntity
import com.sonorastream.app.data.local.entity.FavoriteItemEntity
import com.sonorastream.app.data.local.entity.FollowedArtistEntity
import com.sonorastream.app.data.local.entity.ListenTelemetryEntity
import com.sonorastream.app.data.local.entity.LocalPlaylistEntity
import com.sonorastream.app.data.local.entity.OfflineDownloadEntity
import com.sonorastream.app.data.local.entity.PlaylistTrackEntity
import com.sonorastream.app.data.local.entity.RecentSearchEntity

/**
 * Base de datos SQLite principal de CUT 33 administrada por Room.
 * Conserva el nombre físico `sonorastream.db` y migra explícitamente v1 -> v2 -> v3
 * preservando intactos favoritos, playlists, artistas seguidos, descargas y búsquedas.
 */
@Database(
    entities = [
        FavoriteItemEntity::class,
        LocalPlaylistEntity::class,
        PlaylistTrackEntity::class,
        FollowedArtistEntity::class,
        OfflineDownloadEntity::class,
        RecentSearchEntity::class,
        ListenTelemetryEntity::class,
        DiaryEntryEntity::class,
        AtrilPinEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun favoriteDao(): FavoriteDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun followedArtistDao(): FollowedArtistDao
    abstract fun offlineDownloadDao(): OfflineDownloadDao
    abstract fun recentSearchDao(): RecentSearchDao
    abstract fun diaryDao(): DiaryDao
    abstract fun atrilDao(): AtrilDao

    companion object {
        const val DATABASE_NAME = "sonorastream.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Preserva 100% de favorite_items existentes añadiendo columnas opcionales
                db.execSQL("ALTER TABLE favorite_items ADD COLUMN artist_id TEXT")
                db.execSQL("ALTER TABLE favorite_items ADD COLUMN artist_handle TEXT")
                db.execSQL("ALTER TABLE favorite_items ADD COLUMN genre TEXT")
                db.execSQL("ALTER TABLE favorite_items ADD COLUMN release_date TEXT")
                db.execSQL("ALTER TABLE favorite_items ADD COLUMN description TEXT")
                db.execSQL("ALTER TABLE favorite_items ADD COLUMN country TEXT")
                db.execSQL("ALTER TABLE favorite_items ADD COLUMN codec TEXT")
                db.execSQL("ALTER TABLE favorite_items ADD COLUMN bitrate_kbps INTEGER")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS local_playlists (
                        id TEXT NOT NULL,
                        name TEXT NOT NULL,
                        created_at_epoch_ms INTEGER NOT NULL,
                        updated_at_epoch_ms INTEGER NOT NULL,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS playlist_tracks (
                        playlist_id TEXT NOT NULL,
                        track_id TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL,
                        artwork_url TEXT NOT NULL,
                        stream_url TEXT NOT NULL,
                        duration_ms INTEGER,
                        stream_type TEXT NOT NULL,
                        artist_id TEXT,
                        artist_handle TEXT,
                        genre TEXT,
                        release_date TEXT,
                        description TEXT,
                        country TEXT,
                        codec TEXT,
                        bitrate_kbps INTEGER,
                        sort_order INTEGER NOT NULL,
                        added_at_epoch_ms INTEGER NOT NULL,
                        PRIMARY KEY(playlist_id, track_id),
                        FOREIGN KEY(playlist_id) REFERENCES local_playlists(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_tracks_playlist_id ON playlist_tracks (playlist_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_playlist_tracks_track_id ON playlist_tracks (track_id)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS followed_artists (
                        artist_id TEXT NOT NULL,
                        name TEXT NOT NULL,
                        handle TEXT NOT NULL,
                        location TEXT,
                        bio TEXT,
                        avatar_url TEXT NOT NULL,
                        is_verified INTEGER NOT NULL,
                        latest_known_track_id TEXT,
                        followed_at_epoch_ms INTEGER NOT NULL,
                        PRIMARY KEY(artist_id)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS offline_downloads (
                        track_id TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL,
                        artwork_url TEXT NOT NULL,
                        stream_url TEXT NOT NULL,
                        duration_ms INTEGER,
                        artist_id TEXT,
                        artist_handle TEXT,
                        genre TEXT,
                        release_date TEXT,
                        description TEXT,
                        codec TEXT,
                        bitrate_kbps INTEGER,
                        local_file_path TEXT,
                        status TEXT NOT NULL,
                        progress_percent INTEGER NOT NULL,
                        bytes_downloaded INTEGER NOT NULL,
                        total_bytes INTEGER NOT NULL,
                        updated_at_epoch_ms INTEGER NOT NULL,
                        PRIMARY KEY(track_id)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS recent_searches (
                        query TEXT NOT NULL,
                        searched_at_epoch_ms INTEGER NOT NULL,
                        PRIMARY KEY(query)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS listen_telemetry (
                        session_key TEXT NOT NULL,
                        item_id TEXT NOT NULL,
                        album_key TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL,
                        artwork_url TEXT NOT NULL,
                        stream_url TEXT NOT NULL,
                        stream_type TEXT NOT NULL,
                        artist_id TEXT,
                        artist_handle TEXT,
                        genre TEXT,
                        release_date TEXT,
                        codec TEXT,
                        bitrate_kbps INTEGER,
                        duration_ms INTEGER,
                        listened_ms INTEGER NOT NULL,
                        is_verified_listen INTEGER NOT NULL,
                        started_at_epoch_ms INTEGER NOT NULL,
                        updated_at_epoch_ms INTEGER NOT NULL,
                        PRIMARY KEY(session_key)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_listen_telemetry_item_id ON listen_telemetry (item_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_listen_telemetry_album_key ON listen_telemetry (album_key)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_listen_telemetry_updated_at_epoch_ms ON listen_telemetry (updated_at_epoch_ms)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS diary_entries (
                        id TEXT NOT NULL,
                        item_id TEXT,
                        canonical_key TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL,
                        artwork_url TEXT NOT NULL,
                        stream_url TEXT,
                        stream_type TEXT NOT NULL,
                        artist_id TEXT,
                        artist_handle TEXT,
                        genre TEXT,
                        release_date TEXT,
                        codec TEXT,
                        bitrate_kbps INTEGER,
                        duration_ms INTEGER,
                        format TEXT NOT NULL,
                        note TEXT,
                        is_auto_logged INTEGER NOT NULL,
                        is_first_pressing INTEGER NOT NULL,
                        first_pressing_number INTEGER,
                        logged_at_epoch_ms INTEGER NOT NULL,
                        year_month TEXT NOT NULL,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_diary_entries_item_id ON diary_entries (item_id)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_diary_entries_canonical_key ON diary_entries (canonical_key)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_diary_entries_logged_at_epoch_ms ON diary_entries (logged_at_epoch_ms)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_diary_entries_year_month ON diary_entries (year_month)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS atril_pins (
                        slot_index INTEGER NOT NULL,
                        item_id TEXT NOT NULL,
                        title TEXT NOT NULL,
                        subtitle TEXT NOT NULL,
                        artwork_url TEXT NOT NULL,
                        stream_url TEXT NOT NULL,
                        duration_ms INTEGER,
                        stream_type TEXT NOT NULL,
                        artist_id TEXT,
                        artist_handle TEXT,
                        genre TEXT,
                        release_date TEXT,
                        description TEXT,
                        country TEXT,
                        codec TEXT,
                        bitrate_kbps INTEGER,
                        pinned_at_epoch_ms INTEGER NOT NULL,
                        PRIMARY KEY(slot_index)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_atril_pins_item_id ON atril_pins (item_id)")
            }
        }
    }
}
