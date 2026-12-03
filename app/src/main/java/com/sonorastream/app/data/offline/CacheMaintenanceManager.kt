package com.sonorastream.app.data.offline

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.SimpleCache
import coil3.SingletonImageLoader
import com.sonorastream.app.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mide y limpia la caché temporal (SimpleCache VOD + Coil cache)
 * sin alterar jamás `cut33_offline/` ni la base de datos Room.
 */
@Singleton
class CacheMaintenanceManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @OptIn(UnstableApi::class) private val simpleCache: SimpleCache,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    @OptIn(UnstableApi::class)
    suspend fun getTemporaryCacheBytes(): Long = withContext(ioDispatcher) {
        val audioBytes = runCatching { simpleCache.cacheSpace }.getOrDefault(0L)
        val imageCacheDir = File(context.cacheDir, "image_cache")
        val imageBytes = folderSize(imageCacheDir)
        audioBytes + imageBytes
    }

    @OptIn(UnstableApi::class)
    suspend fun clearTemporaryCache() = withContext(ioDispatcher) {
        runCatching {
            val keys = simpleCache.keys.toList()
            keys.forEach { key ->
                runCatching { simpleCache.removeResource(key) }
            }
        }
        runCatching {
            val imageLoader = SingletonImageLoader.get(context)
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        }
        Unit
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { folderSize(it) } ?: 0L
    }
}
