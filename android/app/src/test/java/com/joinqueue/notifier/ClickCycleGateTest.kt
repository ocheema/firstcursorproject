package com.joinqueue.notifier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

class ClickCycleGateTest {

    @Test
    fun tryBegin_allowsOnlyOneInFlightCycle() {
        val gate = ClickCycleGate()
        assertTrue(gate.tryBegin())
        assertTrue(gate.isInFlight())
        assertFalse("second begin must be rejected while in flight", gate.tryBegin())
        gate.end()
        assertFalse(gate.isInFlight())
        assertTrue("after end, a new cycle may begin", gate.tryBegin())
    }

    @Test
    fun recordSingleClick_countsOnePerSuccessfulDispatch() {
        val gate = ClickCycleGate()
        assertTrue(gate.tryBegin())
        gate.recordSingleClick()
        assertEquals(1, gate.clickCount())
        gate.end()

        assertTrue(gate.tryBegin())
        gate.recordSingleClick()
        assertEquals(2, gate.clickCount())
        gate.end()
    }

    @Test
    fun recordSingleClick_withoutBegin_throws() {
        val gate = ClickCycleGate()
        try {
            gate.recordSingleClick()
            fail("expected IllegalArgumentException")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun reset_clearsInFlightAndCount() {
        val gate = ClickCycleGate()
        assertTrue(gate.tryBegin())
        gate.recordSingleClick()
        gate.reset()
        assertFalse(gate.isInFlight())
        assertEquals(0, gate.clickCount())
        assertTrue(gate.tryBegin())
    }

    @Test
    fun overlappingSchedule_cannotDispatchTwoClicksInOneCycle() {
        // Simulates: timer fires twice while first cycle still verifying.
        val gate = ClickCycleGate()
        var clicksDispatched = 0

        fun simulateCycleTick() {
            if (!gate.tryBegin()) return
            // one DOM click
            clicksDispatched += 1
            gate.recordSingleClick()
            // verification still in flight — do not end yet
        }

        simulateCycleTick()
        simulateCycleTick() // overlapping — must no-op
        assertEquals(1, clicksDispatched)
        assertEquals(1, gate.clickCount())

        gate.end()
        simulateCycleTick()
        assertEquals(2, clicksDispatched)
    }
}

class ClickIntervalTest {

    @Test
    fun nextDelayMs_isWithinBasePlusMinusJitter() {
        val random = Random(42)
        repeat(200) {
            val delay = ClickInterval.nextDelayMs(
                baseSeconds = 10,
                jitterSeconds = 3,
                random = random
            )
            assertTrue("delay=$delay", delay in 7_000L..13_000L)
        }
    }

    @Test
    fun nextDelayMs_floorsAtOneSecondWhenBaseIsVeryShort() {
        val delay = ClickInterval.nextDelayMs(
            baseSeconds = 1,
            jitterSeconds = 3,
            random = Random(0)
        )
        assertTrue("delay=$delay must be >= 1000", delay >= ClickInterval.MIN_DELAY_MS)
    }

    @Test
    fun nextDelayMs_zeroJitter_returnsExactBase() {
        assertEquals(
            10_000L,
            ClickInterval.nextDelayMs(baseSeconds = 10, jitterSeconds = 0, random = Random(1))
        )
    }

    @Test
    fun nextDelayMs_rejectsNonPositiveBaseByCoercingToOneSecondFloor() {
        val delay = ClickInterval.nextDelayMs(
            baseSeconds = 0,
            jitterSeconds = 0,
            random = Random(1)
        )
        assertEquals(ClickInterval.MIN_DELAY_MS, delay)
    }
}

class JsClickScriptTest {

    @Test
    fun clickScript_doesNotDispatchSyntheticClickAndElementClick() {
        val script = JsScripts.CLICK_JOIN_QUEUE
        // Must perform a single element.click()
        assertTrue(script.contains("target.click()"))
        // Must NOT also fire a synthetic MouseEvent/PointerEvent click chain
        assertFalse(
            "script must not dispatchEvent a click (that doubles with target.click())",
            script.contains("dispatchEvent")
        )
        assertEquals(1, Regex("""target\.click\(\)""").findAll(script).count())
    }
}
