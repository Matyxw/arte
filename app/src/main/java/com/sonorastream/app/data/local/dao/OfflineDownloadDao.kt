package com.sonorastream.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sonorastream.app.data.local.entity.OfflineDownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineDownloadDao {

    @Query("SELECT * FROM offline_downloads ORDER BY updated_at_epoch_ms DESC")
    fun observeAllDownloads(): Flow<List<OfflineDownloadEntity>>

    @Query("SELECT * FROM offline_downloads ORDER BY updated_at_epoch_ms DESC")
    suspend fun getAllDownloadsOnce(): List<OfflineDownloadEntity>

    @Query("SELECT * FROM offline_downloads WHERE track_id = :trackId LIMIT 1")
    fun observeDownload(trackId: String): Flow<OfflineDownloadEntity?>

    @Query("SELECT * FROM offline_downloads WHERE track_id = :trackId LIMIT 1")
    suspend fun getDownloadOnce(trackId: String): OfflineDownloadEntity?

    @Query("SELECT * FROM offline_downloads WHERE status = 'COMPLETED' AND local_file_path IS NOT NULL")
    suspend fun getCompletedDownloadsOnce(): List<OfflineDownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDownload(entity: OfflineDownloadEntity)

    @Query("DELETE FROM offline_downloads WHERE track_id = :trackId")
    suspend fun deleteDownload(trackId: String)
}
