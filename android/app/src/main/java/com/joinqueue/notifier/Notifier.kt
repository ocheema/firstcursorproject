package com.joinqueue.notifier

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object Notifier {
    private const val CHANNEL_PROGRESS = "joinqueue_progress"
    private const val CHANNEL_SUCCESS = "joinqueue_success"
    private const val CHANNEL_ALERT = "joinqueue_alert"
    const val FG_ID = 1001
    const val JOINED_ID = 1002
    const val AUTO_FAIL_ID = 1003

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_PROGRESS,
                "Join Queue progress",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Quiet status while retrying Join Queue"
                setShowBadge(false)
            }
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_SUCCESS,
                "Join Queue success",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alert only when Join Queue succeeds"
            }
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ALERT,
                "Join Queue alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Auto-start failures and permission issues"
            }
        )
    }

    fun foregroundNotification(context: Context, text: String = "Waiting to click Join Queue…") =
        NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Join Queue clicker running")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent(context))
            .build()

    fun updateProgress(context: Context, text: String, silent: Boolean = true) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Join Queue clicker running")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(silent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        NotificationManagerCompat.from(context).notify(FG_ID, notification)
    }

    fun showJoined(context: Context) {
        ensureChannel(context)
        NotificationManagerCompat.from(context).cancel(FG_ID)
        val notification = NotificationCompat.Builder(context, CHANNEL_SUCCESS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Joined Feather queue")
            .setContentText("Successfully joined the queue.")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        NotificationManagerCompat.from(context).notify(JOINED_ID, notification)
    }

    fun showAutoStartFailed(context: Context, message: String) {
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERT)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Auto-start couldn't begin")
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        NotificationManagerCompat.from(context).notify(AUTO_FAIL_ID, notification)
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
