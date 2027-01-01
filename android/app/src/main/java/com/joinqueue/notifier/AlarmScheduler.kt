package com.joinqueue.notifier

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

object AlarmScheduler {
    private const val TAG = "AlarmScheduler"
    const val ACTION_START_CLICKER = "com.joinqueue.notifier.action.START_CLICKER"
    const val REQUEST_CODE = 42001

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(AlarmManager::class.java) ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            am.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun cancel(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(operationPendingIntent(context))
        Log.i(TAG, "Cancelled scheduled auto-start")
    }

    /**
     * Arms (or cancels) the next daily auto-start using [AlarmManager.setAlarmClock]
     * so the app can come to the foreground even from a killed state.
     */
    fun scheduleNext(context: Context): Long? {
        if (!Prefs.scheduleEnabled(context)) {
            cancel(context)
            return null
        }
        val am = context.getSystemService(AlarmManager::class.java) ?: return null
        if (!canScheduleExact(context)) {
            Log.w(TAG, "Exact alarms not permitted — not scheduling")
            return null
        }

        val triggerAt = Prefs.nextScheduledStartEpochMs(context)
        val showPi = activityPendingIntent(context)
        val opPi = operationPendingIntent(context)
        val info = AlarmManager.AlarmClockInfo(triggerAt, showPi)
        am.setAlarmClock(info, opPi)
        Log.i(TAG, "Scheduled auto-start at ${ScheduleClock.formatLocal(triggerAt)} ($triggerAt)")
        return triggerAt
    }

    private fun operationPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, StartAlarmReceiver::class.java).apply {
            action = ACTION_START_CLICKER
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun activityPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_CODE + 1,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
