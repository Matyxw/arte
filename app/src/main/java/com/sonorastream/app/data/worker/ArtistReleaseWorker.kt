package com.sonorastream.app.data.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sonorastream.app.R
import com.sonorastream.app.data.local.dao.FollowedArtistDao
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.data.remote.audius.AudiusApiService
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ArtistReleaseWorkerEntryPoint {
    fun followedArtistDao(): FollowedArtistDao
    fun audiusApiService(): AudiusApiService
    fun audioPreferencesRepository(): AudioPreferencesRepository
}

/**
 * Worker periódico en segundo plano (WorkManager) que consulta cortes reales
 * recién publicados en Audius para los artistas seguidos en Room cuando el usuario
 * activó el interruptor único de notificaciones en Ajustes.
 */
class ArtistReleaseWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ArtistReleaseWorkerEntryPoint::class.java
        )

        val prefs = entryPoint.audioPreferencesRepository().preferences.first()
        if (!prefs.artistReleaseNotificationsEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val followedDao = entryPoint.followedArtistDao()
        val audiusApi = entryPoint.audiusApiService()
        val artists = followedDao.getFollowedArtistsOnce()
        if (artists.isEmpty()) return Result.success()

        val locCtx = applicationContext.cut33LocalizedContext()
        ensureChannel(locCtx)

        for (artist in artists) {
            runCatching {
                val tracks = audiusApi.getUserTracks(userId = artist.artistId, limit = 3).data
                val newest = tracks.firstOrNull { it.isStreamable && it.id.isNotBlank() } ?: return@runCatching
                val previousKnownId = artist.latestKnownTrackId

                if (previousKnownId == null) {
                    followedDao.updateLatestKnownTrackId(artist.artistId, newest.id)
                } else if (previousKnownId != newest.id) {
                    followedDao.updateLatestKnownTrackId(artist.artistId, newest.id)
                    postReleaseNotification(
                        context = locCtx,
                        artistId = artist.artistId,
                        artistName = artist.name,
                        trackTitle = newest.title
                    )
                }
            }
        }

        return Result.success()
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        val channelName = context.getString(R.string.notif_channel_releases_name)
        val channelDesc = context.getString(R.string.notif_channel_releases_desc)
        if (existing != null) {
            if (existing.name != channelName || existing.description != channelDesc) {
                existing.name = channelName
                existing.description = channelDesc
                manager.createNotificationChannel(existing)
            }
            return
        }

        val channel = NotificationChannel(
            CHANNEL_ID,
            channelName,
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = channelDesc
        }
        manager.createNotificationChannel(channel)
    }

    private fun postReleaseNotification(
        context: Context,
        artistId: String,
        artistName: String,
        trackTitle: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pendingIntent = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                artistId.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cut33)
            .setContentTitle(context.getString(R.string.notif_new_release_title, artistName))
            .setContentText(context.getString(R.string.notif_new_release_body, trackTitle))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(artistId.hashCode(), notification)
    }

    companion object {
        const val UNIQUE_WORK_NAME = "cut33_artist_release_check"
        private const val CHANNEL_ID = "cut33_artist_releases"
    }
}

@Singleton
class ArtistReleaseNotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun syncEnabled(enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(ArtistReleaseWorker.UNIQUE_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<ArtistReleaseWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            ArtistReleaseWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
