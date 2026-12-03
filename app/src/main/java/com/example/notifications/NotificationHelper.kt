package com.example.notifications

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
import com.example.MainActivity
import com.example.R
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Privacy-first caregiver notifications.
 * Uses VISIBILITY_PRIVATE and a generic public version so sensitive child information
 * is never displayed on the lock screen by default.
 */
object NotificationHelper {

    const val CHANNEL_FAMILY_UPDATES = "family_chart_updates"
    const val CHANNEL_CHECK_IN = "family_check_in"
    private const val WORK_NAME_CHECK_IN = "my_color_day_daily_check_in"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val updatesChannel = NotificationChannel(
            CHANNEL_FAMILY_UPDATES,
            "Caregiver Chart Updates & Milestones",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Notifies caregivers when the shared chart is updated or a positive milestone is reached."
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }

        val checkInChannel = NotificationChannel(
            CHANNEL_CHECK_IN,
            "Scheduled Family Check-In",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Gentle daily reminder for caregivers to reflect and celebrate positive moments."
            lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
        }

        manager.createNotificationChannel(updatesChannel)
        manager.createNotificationChannel(checkInChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showCaregiverUpdateNotification(
        context: Context,
        caregiverName: String,
        newColorLabel: String,
    ) {
        postPrivateNotification(
            context = context,
            channelId = CHANNEL_FAMILY_UPDATES,
            notificationId = 1001,
            privateTitle = "Chart updated by $caregiverName",
            privateBody = "Current level is now $newColorLabel.",
            publicSummary = "A family chart update is available.",
        )
    }

    fun showPositiveMilestoneNotification(
        context: Context,
        milestoneTitle: String,
        milestoneBody: String,
    ) {
        postPrivateNotification(
            context = context,
            channelId = CHANNEL_FAMILY_UPDATES,
            notificationId = 1002,
            privateTitle = milestoneTitle,
            privateBody = milestoneBody,
            publicSummary = "A positive family milestone was recorded.",
        )
    }

    fun showScheduledCheckInNotification(context: Context) {
        postPrivateNotification(
            context = context,
            channelId = CHANNEL_CHECK_IN,
            notificationId = 1003,
            privateTitle = "Family Check-In Time",
            privateBody = "Take a moment to reflect on today's wins and supportive moments.",
            publicSummary = "Your scheduled My Color Day check-in is ready.",
        )
    }

    fun scheduleDailyCheckIn(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!enabled) {
            workManager.cancelUniqueWork(WORK_NAME_CHECK_IN)
            return
        }

        val now = Calendar.getInstance()
        val nextRun = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }
        val initialDelayMs = (nextRun.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)

        val request = PeriodicWorkRequestBuilder<CheckInReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            WORK_NAME_CHECK_IN,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    private fun postPrivateNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        privateTitle: String,
        privateBody: String,
        publicSummary: String,
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val publicNotification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("My Color Day")
            .setContentText(publicSummary)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        val privateNotification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(privateTitle)
            .setContentText(privateBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(privateBody))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicNotification)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, privateNotification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently; ignore safely
        }
    }
}

class CheckInReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        NotificationHelper.showScheduledCheckInNotification(applicationContext)
        return Result.success()
    }
}
