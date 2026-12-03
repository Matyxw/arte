package com.sonorastream.app.data.offline

import android.content.Context
import com.sonorastream.app.data.local.dao.OfflineDownloadDao
import com.sonorastream.app.data.local.entity.OfflineDownloadEntity
import com.sonorastream.app.data.mapper.toDomain
import com.sonorastream.app.di.IoDispatcher
import com.sonorastream.app.di.MediaHttpClient
import com.sonorastream.app.domain.model.OfflineDownloadItem
import com.sonorastream.app.domain.model.OfflineDownloadStatus
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.domain.model.StreamType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Gestor real de descargas offline para cortes on-demand de Audius.
 * Almacena cada pista en `filesDir/cut33_offline/` usando escritura atómica (.part -> .audio)
 * y persiste progreso/estado en Room. Nunca descarga radios en vivo.
 */
@Singleton
class OfflineDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @MediaHttpClient private val okHttpClient: OkHttpClient,
    private val offlineDownloadDao: OfflineDownloadDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val offlineDir: File = File(context.filesDir, OFFLINE_DIR_NAME).apply { mkdirs() }

    fun observeAllDownloads(): Flow<List<OfflineDownloadItem>> {
        return offlineDownloadDao.observeAllDownloads().map { list ->
            list.map { it.toDomain() }
        }
    }

    fun observeDownload(trackId: String): Flow<OfflineDownloadItem?> {
        return offlineDownloadDao.observeDownload(trackId).map { it?.toDomain() }
    }

    /**
     * Consulta rápida sin bloqueo SQLite usada por Media3 OfflineFirstDataSource.
     * Solo devuelve archivos finalizados y renombrados a `.audio`.
     */
    fun getCompletedFile(trackId: String): File? {
        val file = finalFileFor(trackId)
        return if (file.exists() && file.length() > 0L) file else null
    }

    suspend fun getTotalOfflineBytes(): Long = withContext(ioDispatcher) {
        offlineDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".audio") }
            ?.sumOf { it.length() }
            ?: 0L
    }

    fun enqueueDownload(item: PlayableItem) {
        if (item.type != StreamType.ON_DEMAND_TRACK) return
        if (item.streamUrl.isBlank()) return

        if (getCompletedFile(item.id) != null) {
            scope.launch {
                val existing = offlineDownloadDao.getDownloadOnce(item.id)
                val finalFile = finalFileFor(item.id)
                if (existing == null || existing.status != OfflineDownloadStatus.COMPLETED.name) {
                    offlineDownloadDao.upsertDownload(
                        buildEntity(
                            item = item,
                            status = OfflineDownloadStatus.COMPLETED,
                            progress = 100,
                            bytes = finalFile.length(),
                            total = finalFile.length(),
                            localPath = finalFile.absolutePath
                        )
                    )
                }
            }
            return
        }

        if (activeJobs[item.id]?.isActive == true) return

        val job = scope.launch {
            runCatching {
                downloadTrackInternal(item)
            }.onFailure { throwable ->
                if (throwable !is CancellationException) {
                    partFileFor(item.id).delete()
                    offlineDownloadDao.upsertDownload(
                        buildEntity(
                            item = item,
                            status = OfflineDownloadStatus.FAILED,
                            progress = 0,
                            bytes = 0L,
                            total = 0L,
                            localPath = null
                        )
                    )
                }
            }
            activeJobs.remove(item.id)
        }
        activeJobs[item.id] = job
    }

    suspend fun removeDownload(trackId: String) = withContext(ioDispatcher) {
        activeJobs.remove(trackId)?.cancel()
        partFileFor(trackId).delete()
        finalFileFor(trackId).delete()
        offlineDownloadDao.deleteDownload(trackId)
    }

    private suspend fun downloadTrackInternal(item: PlayableItem) {
        offlineDir.mkdirs()
        val partFile = partFileFor(item.id)
        val finalFile = finalFileFor(item.id)

        offlineDownloadDao.upsertDownload(
            buildEntity(
                item = item,
                status = OfflineDownloadStatus.QUEUED,
                progress = 0,
                bytes = 0L,
                total = 0L,
                localPath = null
            )
        )

        val request = Request.Builder()
            .url(item.streamUrl)
            .header("User-Agent", "Cut33/Offline (Android)")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code}")
            }
            val body = response.body ?: throw IllegalStateException("Empty body")
            val totalBytes = body.contentLength().coerceAtLeast(0L)
            var downloaded = 0L
            var lastReportedPercent = -1
            var lastReportMs = 0L

            offlineDownloadDao.upsertDownload(
                buildEntity(
                    item = item,
                    status = OfflineDownloadStatus.DOWNLOADING,
                    progress = 0,
                    bytes = 0L,
                    total = totalBytes,
                    localPath = null
                )
            )

            body.byteStream().use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val percent = if (totalBytes > 0L) {
                            ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                        } else {
                            // Estimación conservadora si el CDN omite Content-Length
                            ((downloaded / (64L * 1024L)).toInt()).coerceIn(5, 95)
                        }
                        val now = System.currentTimeMillis()
                        if (percent - lastReportedPercent >= 4 || now - lastReportMs >= 300L) {
                            lastReportedPercent = percent
                            lastReportMs = now
                            offlineDownloadDao.upsertDownload(
                                buildEntity(
                                    item = item,
                                    status = OfflineDownloadStatus.DOWNLOADING,
                                    progress = percent,
                                    bytes = downloaded,
                                    total = totalBytes,
                                    localPath = null
                                )
                            )
                        }
                    }
                    output.flush()
                }
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            val finalBytes = finalFile.length()
            offlineDownloadDao.upsertDownload(
                buildEntity(
                    item = item,
                    status = OfflineDownloadStatus.COMPLETED,
                    progress = 100,
                    bytes = finalBytes,
                    total = if (totalBytes > 0L) totalBytes else finalBytes,
                    localPath = finalFile.absolutePath
                )
            )
        }
    }

    private fun buildEntity(
        item: PlayableItem,
        status: OfflineDownloadStatus,
        progress: Int,
        bytes: Long,
        total: Long,
        localPath: String?
    ): OfflineDownloadEntity {
        return OfflineDownloadEntity(
            trackId = item.id,
            title = item.title,
            subtitle = item.subtitle,
            artworkUrl = item.artworkUrl,
            streamUrl = item.streamUrl,
            durationMs = item.durationMs,
            artistId = item.metadata.artistId,
            artistHandle = item.metadata.artistHandle,
            genre = item.metadata.genre,
            releaseDate = item.metadata.releaseDate,
            description = item.metadata.description,
            codec = item.metadata.codec,
            bitrateKbps = item.metadata.bitrateKbps,
            localFilePath = localPath,
            status = status.name,
            progressPercent = progress,
            bytesDownloaded = bytes,
            totalBytes = total,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    private fun safeFileKey(trackId: String): String {
        return trackId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }

    private fun partFileFor(trackId: String): File = File(offlineDir, "${safeFileKey(trackId)}.part")
    private fun finalFileFor(trackId: String): File = File(offlineDir, "${safeFileKey(trackId)}.audio")

    companion object {
        private const val OFFLINE_DIR_NAME = "cut33_offline"
    }
}
