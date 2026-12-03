package com.sonorastream.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sonorastream.app.data.local.entity.DiaryEntryEntity
import com.sonorastream.app.data.local.entity.ListenTelemetryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DiaryDao {

    // Capa 1: Telemetría de sesión
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTelemetry(entity: ListenTelemetryEntity)

    @Query("SELECT * FROM listen_telemetry WHERE session_key = :sessionKey LIMIT 1")
    suspend fun getTelemetryBySession(sessionKey: String): ListenTelemetryEntity?

    @Query(
        """
        SELECT * FROM listen_telemetry
        WHERE album_key = :albumKey
          AND updated_at_epoch_ms >= :sinceEpochMs
        ORDER BY updated_at_epoch_ms DESC
        """
    )
    suspend fun getAlbumTelemetrySince(
        albumKey: String,
        sinceEpochMs: Long
    ): List<ListenTelemetryEntity>

    @Query(
        """
        SELECT * FROM listen_telemetry
        WHERE is_verified_listen = 1
          AND updated_at_epoch_ms >= :sinceEpochMs
        ORDER BY updated_at_epoch_ms DESC
        """
    )
    fun observeVerifiedTelemetrySince(sinceEpochMs: Long): Flow<List<ListenTelemetryEntity>>

    @Query(
        """
        SELECT * FROM listen_telemetry
        WHERE is_verified_listen = 1
          AND updated_at_epoch_ms >= :sinceEpochMs
        ORDER BY updated_at_epoch_ms DESC
        """
    )
    suspend fun getVerifiedTelemetrySinceOnce(sinceEpochMs: Long): List<ListenTelemetryEntity>

    // Capa 2: Entradas consolidadas del Diario
    @Query("SELECT * FROM diary_entries ORDER BY logged_at_epoch_ms DESC")
    fun observeAllDiaryEntries(): Flow<List<DiaryEntryEntity>>

    @Query("SELECT * FROM diary_entries ORDER BY logged_at_epoch_ms DESC")
    suspend fun getAllDiaryEntriesOnce(): List<DiaryEntryEntity>

    @Query(
        """
        SELECT * FROM diary_entries
        WHERE logged_at_epoch_ms >= :sinceEpochMs
        ORDER BY logged_at_epoch_ms DESC
        """
    )
    fun observeDiaryEntriesSince(sinceEpochMs: Long): Flow<List<DiaryEntryEntity>>

    @Query(
        """
        SELECT * FROM diary_entries
        WHERE logged_at_epoch_ms >= :sinceEpochMs
        ORDER BY logged_at_epoch_ms DESC
        """
    )
    suspend fun getDiaryEntriesSinceOnce(sinceEpochMs: Long): List<DiaryEntryEntity>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM diary_entries
            WHERE canonical_key = :canonicalKey
              AND logged_at_epoch_ms >= :sinceEpochMs
        )
        """
    )
    suspend fun hasEntryForCanonicalSince(canonicalKey: String, sinceEpochMs: Long): Boolean

    @Query("SELECT COALESCE(MAX(first_pressing_number), 0) FROM diary_entries WHERE is_first_pressing = 1")
    suspend fun getMaxFirstPressingNumber(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDiaryEntry(entry: DiaryEntryEntity)

    @Query("UPDATE diary_entries SET note = :note, format = :format WHERE id = :entryId")
    suspend fun updateDiaryNoteAndFormat(entryId: String, note: String?, format: String)

    @Query("DELETE FROM diary_entries WHERE id = :entryId")
    suspend fun deleteDiaryEntry(entryId: String)
}
