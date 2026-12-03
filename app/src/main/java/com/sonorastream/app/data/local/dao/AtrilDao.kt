package com.sonorastream.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sonorastream.app.data.local.entity.AtrilPinEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AtrilDao {

    @Query("SELECT * FROM atril_pins ORDER BY slot_index ASC")
    fun observePinnedItems(): Flow<List<AtrilPinEntity>>

    @Query("SELECT * FROM atril_pins ORDER BY slot_index ASC")
    suspend fun getPinnedItemsOnce(): List<AtrilPinEntity>

    @Query("SELECT item_id FROM atril_pins")
    fun observePinnedItemIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPin(pin: AtrilPinEntity)

    @Query("DELETE FROM atril_pins WHERE item_id = :itemId")
    suspend fun deleteByItemId(itemId: String)

    @Query("DELETE FROM atril_pins WHERE slot_index = :slotIndex")
    suspend fun deleteBySlotIndex(slotIndex: Int)
}
