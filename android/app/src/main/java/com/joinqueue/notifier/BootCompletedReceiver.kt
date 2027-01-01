package com.joinqueue.notifier

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** Re-arms the daily auto-start after reboot or app update. */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        Log.i(TAG, "Re-arming schedule after $action")
        if (Prefs.scheduleEnabled(context)) {
            val next = AlarmScheduler.scheduleNext(context)
            if (next == null && !AlarmScheduler.canScheduleExact(context)) {
                Notifier.showAutoStartFailed(
                    context,
                    "Schedule re-arm failed after $action: exact alarms not allowed."
                )
            }
        } else {
            AlarmScheduler.cancel(context)
        }
    }

    companion object {
        private const val TAG = "BootCompletedReceiver"
    }
}
