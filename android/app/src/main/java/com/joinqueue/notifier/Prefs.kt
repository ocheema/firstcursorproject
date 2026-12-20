package com.joinqueue.notifier

import android.content.Context
import kotlin.math.max
import kotlin.random.Random

object Prefs {
    private const val NAME = "joinqueue_prefs"

    const val DEFAULT_URL =
        "https://feather.openai.com/campaigns/e27f8b7b-7b84-408b-801d-7437f012e1c1?tab=tasks&is_admin_view=false"

    /** Default base interval in seconds (matches prior ~10s click cadence). */
    const val DEFAULT_INTERVAL_SECONDS = 10

    /** Randomization window applied around the base interval (± seconds). */
    const val INTERVAL_JITTER_SECONDS = 3

    private const val MIN_DELAY_MS = 1000L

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

    fun setRunning(context: Context, running: Boolean) {
        prefs(context).edit().putBoolean("running", running).apply()
    }

    fun setStatus(context: Context, status: String) {
        prefs(context).edit().putString("status", status).apply()
    }

    /**
     * Next delay between click attempts: base interval ± 3 seconds,
     * clamped to at least 1 second.
     */
    fun nextClickDelayMs(context: Context): Long {
        val baseMs = clickIntervalSeconds(context) * 1000L
        val jitterMs = INTERVAL_JITTER_SECONDS * 1000L
        val delay = baseMs + Random.nextLong(-jitterMs, jitterMs + 1)
        return max(MIN_DELAY_MS, delay)
    }
}
