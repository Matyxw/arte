package com.sonorastream.app.data.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sonorastream.app.MainActivity
import com.sonorastream.app.R
import com.sonorastream.app.data.preferences.AudioPreferencesRepository
import com.sonorastream.app.domain.repository.DiaryRepository
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WeeklyRecapWorkerEntryPoint {
    fun audioPreferencesRepository(): AudioPreferencesRepository
    fun diaryRepository(): DiaryRepository
}

/**
 * Worker semanal opt-in de los lunes (CUT 33 v7.0 §7.4).
 * Utiliza EntryPointAccessors igual que ArtistReleaseWorker (cero dependencia @HiltWorker).
 */
class WeeklyRecapWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            WeeklyRecapWorkerEntryPoint::class.java
        )

        val prefs = entryPoint.audioPreferencesRepository().preferences.first()
        if (!prefs.weeklyRecapEnabled) return Result.success()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return Result.success()
        }

        val summary = entryPoint.diaryRepository().getWeeklyRecapOnce()
        if (summary.items.isEmpty() || summary.totalVerifiedListens <= 0) {
            return Result.success()
        }

        val locCtx = applicationContext.cut33LocalizedContext()
        ensureChannel(locCtx)

        val launchIntent = Intent(locCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_WEEKLY_RECAP, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            locCtx,
            WEEKLY_RECAP_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(locCtx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cut33)
            .setContentTitle(locCtx.getString(R.string.weekly_recap_notif_title))
            .setContentText(
                locCtx.resources.getQuantityString(
                    R.plurals.weekly_recap_notif_body,
                    summary.items.size,
                    summary.items.size
                )
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(locCtx)
            .notify(WEEKLY_RECAP_NOTIF_ID, notification)

        return Result.success()
    }

    private fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        val channelName = context.getString(R.string.weekly_recap_notif_channel_name)
        val channelDesc = context.getString(R.string.weekly_recap_notif_channel_desc)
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

    companion object {
        const val UNIQUE_WORK_NAME = "cut33_weekly_recap_monday"
        const val EXTRA_OPEN_WEEKLY_RECAP = "cut33_open_weekly_recap"
        private const val CHANNEL_ID = "cut33_weekly_recap"
        private const val WEEKLY_RECAP_NOTIF_ID = 3307
        private const val WEEKLY_RECAP_REQUEST_CODE = 3308
    }
}

@Singleton
class WeeklyRecapNotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun syncEnabled(enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(WeeklyRecapWorker.UNIQUE_WORK_NAME)
            return
        }

        val delayMillis = computeDelayUntilNextMondayMorningMs()
        val request = PeriodicWorkRequestBuilder<WeeklyRecapWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WeeklyRecapWorker.UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    private fun computeDelayUntilNextMondayMorningMs(): Long {
        val now = ZonedDateTime.now()
        var target = now
            .withHour(9)
            .withMinute(0)
            .withSecond(0)
            .withNano(0)
        while (target.dayOfWeek != DayOfWeek.MONDAY || !target.isAfter(now)) {
            target = target.plusDays(1)
        }
        return Duration.between(now, target).toMillis().coerceAtLeast(60_000L)
    }
}
