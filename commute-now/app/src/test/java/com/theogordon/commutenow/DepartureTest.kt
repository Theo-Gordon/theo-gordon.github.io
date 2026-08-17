package com.theogordon.commutenow

import com.theogordon.commutenow.data.model.Departure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class DepartureTest {

    private val now: Instant = Instant.parse("2026-08-17T08:00:00Z")

    private fun departure(secondsOut: Long, scheduledSecondsOut: Long = secondsOut) = Departure(
        line = "N",
        headsign = "Embarcadero",
        expectedDeparture = now.plusSeconds(secondsOut),
        scheduledDeparture = now.plusSeconds(scheduledSecondsOut),
        isRealtime = true,
    )

    @Test
    fun `minutes until rounds down`() {
        assertEquals(3L, departure(secondsOut = 239).minutesUntil(now))
    }

    @Test
    fun `a departure already gone reads as zero rather than negative`() {
        assertEquals(0L, departure(secondsOut = -120).minutesUntil(now))
    }

    @Test
    fun `delay is measured against the timetable`() {
        val late = departure(secondsOut = 600, scheduledSecondsOut = 300)
        assertEquals(Duration.ofMinutes(5), late.delay())
    }

    @Test
    fun `a departure inside the walk time is not catchable`() {
        val walk = Duration.ofMinutes(4)
        assertFalse(departure(secondsOut = 120).isCatchable(now, walk))
    }

    @Test
    fun `slack keeps a sprint out of the catchable set`() {
        val walk = Duration.ofMinutes(4)
        // 4m10s out with a 4m walk: reachable in principle, not with 60s of slack.
        assertFalse(departure(secondsOut = 250).isCatchable(now, walk))
        assertTrue(departure(secondsOut = 301).isCatchable(now, walk))
    }
}
