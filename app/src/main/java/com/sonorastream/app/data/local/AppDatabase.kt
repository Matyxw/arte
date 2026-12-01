package com.sonorastream.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.sonorastream.app.data.local.dao.FavoriteDao
import com.sonorastream.app.data.local.entity.FavoriteItemEntity

/**
 * Base de datos SQLite principal de SonoraStream administrada por Room.
 */
@Database(
    entities = [FavoriteItemEntity::class],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun favoriteDao(): FavoriteDao

    companion object {
        const val DATABASE_NAME = "sonorastream.db"
    }
}
