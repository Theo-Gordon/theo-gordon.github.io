package com.theogordon.commutenow.data.transit

import com.theogordon.commutenow.data.model.StopBoard
import com.theogordon.commutenow.data.settings.StopConfig

/**
 * Real-time departures for a stop.
 *
 * Everything region-specific sits behind this interface. 511 covers the Bay Area; moving cities
 * means writing one more implementation (a GTFS-RT reader, Transitland, an agency's own API) and
 * changing nothing above this line.
 */
interface TransitSource {
    /**
     * Departures for [stop], soonest first, already filtered to [StopConfig.lines] if set.
     *
     * Throws on transport or parse failure — the repository decides what a failure means for
     * the UI, this just reports it.
     */
    suspend fun departures(stop: StopConfig, limit: Int = 3): StopBoard
}
