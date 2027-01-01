package com.joinqueue.notifier

import android.content.Context

object Prefs {
    private const val NAME = "joinqueue_prefs"

    const val DEFAULT_URL =
        "https://feather.openai.com/campaigns/e27f8b7b-7b84-408b-801d-7437f012e1c1?tab=tasks&is_admin_view=false"

    const val DEFAULT_INTERVAL_SECONDS = ClickInterval.DEFAULT_BASE_SECONDS
    const val INTERVAL_JITTER_SECONDS = ClickInterval.JITTER_SECONDS

    private fun prefs(context: Context) =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun campaignUrl(context: Context): String =
        prefs(context).getString("campaign_url", DEFAULT_URL) ?: DEFAULT_URL

    fun clickIntervalSeconds(context: Context): Int =
        prefs(context).getInt("click_interval_seconds", DEFAULT_INTERVAL_SECONDS)
            .coerceAtLeast(1)

    fun isRunning(context: Context): Boolean =
        prefs(context).getBoolean("running", false)

    fun status(context: Context): String =
        prefs(context).getString("status", "idle") ?: "idle"

    fun scheduleEnabled(context: Context): Boolean =
        prefs(context).getBoolean("schedule_enabled", true)

    fun scheduleHour(context: Context): Int =
        prefs(context).getInt("schedule_hour", ScheduleClock.DEFAULT_HOUR).coerceIn(0, 23)

    fun scheduleMinute(context: Context): Int =
        prefs(context).getInt("schedule_minute", ScheduleClock.DEFAULT_MINUTE).coerceIn(0, 59)

    fun save(context: Context, campaignUrl: String) {
        prefs(context).edit()
            .putString("campaign_url", campaignUrl.trim())
            .apply()
    }

    fun setClickIntervalSeconds(context: Context, seconds: Int) {
        prefs(context).edit()
            .putInt("click_interval_seconds", seconds.coerceAtLeast(1))
            .apply()
    }

    fun setScheduleEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("schedule_enabled", enabled).apply()
    }

    fun setScheduleTime(context: Context, hour: Int, minute: Int) {
        prefs(context).edit()
            .putInt("schedule_hour", hour.coerceIn(0, 23))
            .putInt("schedule_minute", minute.coerceIn(0, 59))
            .apply()
    }

    fun setRunning(context: Context, running: Boolean) {
        prefs(context).edit().putBoolean("running", running).apply()
    }

    fun setStatus(context: Context, status: String) {
        prefs(context).edit().putString("status", status).apply()
    }

    fun nextClickDelayMs(context: Context): Long =
        ClickInterval.nextDelayMs(
            baseSeconds = clickIntervalSeconds(context),
            jitterSeconds = INTERVAL_JITTER_SECONDS
        )

    fun nextScheduledStartEpochMs(context: Context, nowEpochMs: Long = System.currentTimeMillis()): Long =
        ScheduleClock.nextTriggerEpochMs(
            hour = scheduleHour(context),
            minute = scheduleMinute(context),
            nowEpochMs = nowEpochMs
        )
}
