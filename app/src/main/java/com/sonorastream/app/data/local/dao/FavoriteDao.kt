package com.sonorastream.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sonorastream.app.data.local.entity.FavoriteItemEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object (DAO) reactivo de Room para gestionar favoritos offline.
 */
@Dao
interface FavoriteDao {

    @Query("SELECT * FROM favorite_items ORDER BY added_at_epoch_ms DESC")
    fun observeAllFavorites(): Flow<List<FavoriteItemEntity>>

    @Query("SELECT id FROM favorite_items")
    fun observeFavoriteIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_items WHERE id = :itemId)")
    suspend fun isFavorite(itemId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(item: FavoriteItemEntity)

    @Query("DELETE FROM favorite_items WHERE id = :itemId")
    suspend fun deleteById(itemId: String)
}
