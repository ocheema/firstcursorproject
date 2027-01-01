package com.joinqueue.notifier

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * Fires at the scheduled local time: re-arms tomorrow, starts the FGS,
 * and brings [MainActivity] up with auto-start so the WebView clicker can run.
 */
class StartAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != AlarmScheduler.ACTION_START_CLICKER) return
        Log.i(TAG, "Auto-start alarm fired")

        // Always re-arm the next day first
        AlarmScheduler.scheduleNext(context)

        if (!Prefs.scheduleEnabled(context)) {
            Log.i(TAG, "Schedule disabled — ignoring fire")
            return
        }

        if (!AlarmScheduler.canScheduleExact(context)) {
            Notifier.showAutoStartFailed(
                context,
                "Auto-start couldn't begin: allow Exact alarms in system settings."
            )
            return
        }

        try {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ClickerForegroundService::class.java)
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start foreground service", t)
            Notifier.showAutoStartFailed(
                context,
                "Auto-start couldn't begin: foreground service blocked."
            )
            return
        }

        val launch = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_AUTO_START
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            putExtra(MainActivity.EXTRA_AUTO_START, true)
        }
        try {
            context.startActivity(launch)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to launch MainActivity", t)
            Notifier.showAutoStartFailed(
                context,
                "Auto-start couldn't begin: unable to open the app UI."
            )
        }
    }

    companion object {
        private const val TAG = "StartAlarmReceiver"
    }
}
