package com.theogordon.commutenow.data.model

import java.time.Duration
import java.time.Instant

/** Which way you are travelling. The board picks one on launch; you can flip it. */
enum class Direction { TO_WORK, TO_HOME }

/**
 * One upcoming vehicle at one stop.
 *
 * [expectedDeparture] is the realtime prediction when [isRealtime] is true and the timetable
 * time otherwise, so callers can always just do the arithmetic against it.
 */
data class Departure(
    val line: String,
    val headsign: String,
    val expectedDeparture: Instant,
    val scheduledDeparture: Instant?,
    val isRealtime: Boolean,
) {
    fun timeUntil(now: Instant): Duration = Duration.between(now, expectedDeparture)

    /** Minutes rounded down, floored at zero — "0 min" reads better than a negative. */
    fun minutesUntil(now: Instant): Long = timeUntil(now).toMinutes().coerceAtLeast(0)

    /** How late the realtime prediction is against the timetable, if we know both. */
    fun delay(): Duration? =
        scheduledDeparture?.let { Duration.between(it, expectedDeparture) }

    /**
     * Can you physically make it? A departure you cannot walk to is noise on a glance screen.
     * [slack] keeps a departure you would have to sprint for out of the "catchable" set.
     */
    fun isCatchable(now: Instant, walk: Duration, slack: Duration = Duration.ofSeconds(60)): Boolean =
        timeUntil(now) >= walk.plus(slack)
}

/** Departures for one stop, in the direction the board is currently showing. */
data class StopBoard(
    val stopName: String,
    val stopCode: String,
    val walkTime: Duration,
    val departures: List<Departure>,
)

/**
 * Bike share availability at one station.
 *
 * Both halves matter and they are not symmetric: you need [bikesAvailable] where you start and
 * [docksAvailable] where you finish. A full destination station strands you as surely as an
 * empty origin one.
 */
data class BikeStation(
    val name: String,
    val stationId: String,
    val walkTime: Duration,
    val bikesAvailable: Int,
    val ebikesAvailable: Int,
    val docksAvailable: Int,
    val isRenting: Boolean,
    val isReturning: Boolean,
) {
    val classicBikesAvailable: Int get() = (bikesAvailable - ebikesAvailable).coerceAtLeast(0)
}

/** Whether a section's data is worth trusting, and why it might not be. */
sealed interface SectionState<out T> {
    /** No data yet and none cached — first ever launch, or cache cleared. */
    data object Loading : SectionState<Nothing>

    /** Data we have. [fetchedAt] drives the "updated Ns ago" line and the stale treatment. */
    data class Ready<T>(val value: T, val fetchedAt: Instant) : SectionState<T>

    /** Refresh failed. [cached] is the last good value, if there was one. */
    data class Failed<T>(
        val cached: T?,
        val cachedAt: Instant?,
        val reason: String,
    ) : SectionState<T>
}

/**
 * Everything the glance screen renders.
 *
 * The two sections carry their own state on purpose: 511 being down should not blank out bike
 * share, and vice versa. Whichever lands first gets drawn first.
 */
data class CommuteBoard(
    val direction: Direction,
    val transit: SectionState<List<StopBoard>>,
    val originStation: SectionState<BikeStation>,
    val destinationStation: SectionState<BikeStation>,
)
