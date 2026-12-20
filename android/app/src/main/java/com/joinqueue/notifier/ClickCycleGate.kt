package com.joinqueue.notifier

import kotlin.math.max
import kotlin.random.Random

/**
 * Pure helpers for one-click-per-cycle scheduling.
 * Kept Android-free so JVM unit tests can cover them.
 */
object ClickInterval {
    const val DEFAULT_BASE_SECONDS = 10
    const val JITTER_SECONDS = 3
    const val MIN_DELAY_MS = 1_000L

    /**
     * Delay until the next click: [baseSeconds] ± [jitterSeconds], floored at [MIN_DELAY_MS].
     */
    fun nextDelayMs(
        baseSeconds: Int,
        jitterSeconds: Int = JITTER_SECONDS,
        random: Random = Random.Default
    ): Long {
        val baseMs = baseSeconds.coerceAtLeast(1) * 1000L
        val jitterMs = jitterSeconds.coerceAtLeast(0) * 1000L
        val delay = if (jitterMs == 0L) {
            baseMs
        } else {
            baseMs + random.nextLong(-jitterMs, jitterMs + 1)
        }
        return max(MIN_DELAY_MS, delay)
    }
}

/**
 * Ensures only one click cycle is active at a time (no overlapping attempts).
 */
class ClickCycleGate {
    @Volatile
    private var inFlight: Boolean = false

    @Volatile
    private var clickCount: Int = 0

    fun isInFlight(): Boolean = inFlight

    fun clickCount(): Int = clickCount

    /** Begin a cycle. Returns false if a cycle is already running. */
    fun tryBegin(): Boolean {
        synchronized(this) {
            if (inFlight) return false
            inFlight = true
            return true
        }
    }

    /** Record that exactly one click was dispatched in the current cycle. */
    fun recordSingleClick() {
        synchronized(this) {
            require(inFlight) { "recordSingleClick without an active cycle" }
            clickCount += 1
        }
    }

    /** End the cycle so the next scheduled attempt may run. */
    fun end() {
        synchronized(this) {
            inFlight = false
        }
    }

    fun reset() {
        synchronized(this) {
            inFlight = false
            clickCount = 0
        }
    }
}
