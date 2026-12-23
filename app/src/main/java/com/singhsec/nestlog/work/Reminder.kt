package com.singhsec.nestlog.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.singhsec.nestlog.MainActivity
import com.singhsec.nestlog.R
import com.singhsec.nestlog.core.Logic
import com.singhsec.nestlog.data.NesthavenDb
import java.util.concurrent.TimeUnit

/**
 * Gentle feeding-interval reminder. Scheduled after each feed log when the
 * parent opts in; checks the actual last feed before notifying so a feed
 * logged in the meantime (phone, watch, widget) suppresses the nudge.
 */
class FeedReminderWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val childId = inputData.getLong(KEY_CHILD_ID, 0)
        val intervalMs = inputData.getLong(KEY_INTERVAL_MS, 3 * 3600_000L)
        if (childId == 0L) return Result.success()
        val dao = NesthavenDb.get(applicationContext).dao()
        val child = dao.children().firstOrNull { it.id == childId } ?: return Result.success()
        val lastFeed = dao.latestFeed(childId) ?: return Result.success()
        val now = System.currentTimeMillis()
        if (!shouldNotify(lastFeed.startMs, now, intervalMs)) {
            // Fed since scheduling; the newer log scheduled its own reminder.
            return Result.success()
        }
        notify(applicationContext, child.name, Logic.formatAgo(lastFeed.startMs, now))
        return Result.success()
    }

    private fun notify(context: Context, childName: String, ago: String) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Feeding reminders", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "A gentle nudge when it has been a while since the last feed." }
        )
        val intent = Intent(context, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            context, 42, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Time since $childName's last feed: $ago")
            .setContentText("Tap to log the next feed in Nesthaven.")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID + childName.hashCode(), notification)
    }

    companion object {
        private const val CHANNEL = "feeding_reminders"
        private const val NOTIFICATION_ID = 1001
        private const val KEY_CHILD_ID = "child_id"
        private const val KEY_INTERVAL_MS = "interval_ms"
        private const val WORK_NAME = "feed_reminder"

        /** Notify only if no feed landed since scheduling (5m grace). */
        fun shouldNotify(lastFeedStartMs: Long, nowMs: Long, intervalMs: Long): Boolean =
            nowMs - lastFeedStartMs >= intervalMs - 5 * 60_000L

        /** Delay until reminder is due, from the last feed (min 1m). */
        fun delayMs(lastFeedStartMs: Long?, nowMs: Long, intervalMs: Long): Long =
            if (lastFeedStartMs == null) intervalMs
            else (lastFeedStartMs + intervalMs - nowMs).coerceAtLeast(60_000L)

        fun schedule(
            context: Context,
            childId: Long,
            intervalHours: Float,
            delayMs: Long? = null
        ) {
            val intervalMs = (intervalHours * 3600_000f).toLong().coerceAtLeast(15 * 60_000L)
            val request = OneTimeWorkRequestBuilder<FeedReminderWorker>()
                .setInitialDelay(
                    (delayMs ?: intervalMs).coerceAtLeast(60_000L),
                    TimeUnit.MILLISECONDS
                )
                .setInputData(workDataOf(KEY_CHILD_ID to childId, KEY_INTERVAL_MS to intervalMs))
                .addTag(WORK_NAME)
                .build()
            // Per-child unique work: twins/siblings must not overwrite each other.
            WorkManager.getInstance(context).enqueueUniqueWork(
                "${WORK_NAME}_$childId", ExistingWorkPolicy.REPLACE, request
            )
        }

        fun cancel(context: Context, childId: Long? = null) {
            if (childId != null) {
                WorkManager.getInstance(context).cancelUniqueWork("${WORK_NAME}_$childId")
            } else {
                WorkManager.getInstance(context).cancelAllWorkByTag(WORK_NAME)
            }
        }
    }
}
