package com.theogordon.commutenow.data

import com.theogordon.commutenow.data.bikeshare.BikeShareSource
import com.theogordon.commutenow.data.model.BikeStation
import com.theogordon.commutenow.data.model.Departure
import com.theogordon.commutenow.data.model.StopBoard
import com.theogordon.commutenow.data.settings.BikeStationConfig
import com.theogordon.commutenow.data.settings.StopConfig
import com.theogordon.commutenow.data.transit.TransitSource
import kotlinx.coroutines.delay
import java.time.Instant

/**
 * Plausible data so the scaffold runs and the previews render before either real source exists.
 *
 * These deliberately return *awkward* data — a departure you cannot catch, a nearly empty dock,
 * an uneven arrival spacing — because those are the cases the layout has to survive, and a happy
 * path of "3, 8, 14 min" tells you nothing about whether the design works.
 */
object FakeSources {

    fun transit(now: () -> Instant = Instant::now) = TransitSource { stop, limit ->
        delay(FAKE_LATENCY_MS)
        val base = now()
        StopBoard(
            stopName = stop.displayName,
            stopCode = stop.stopCode,
            walkTime = stop.walkTime,
            departures = listOf(
                Departure(
                    line = "N",
                    headsign = "Embarcadero",
                    expectedDeparture = base.plusSeconds(150),
                    scheduledDeparture = base.plusSeconds(60),
                    isRealtime = true,
                ),
                Departure(
                    line = "N",
                    headsign = "Embarcadero",
                    expectedDeparture = base.plusSeconds(660),
                    scheduledDeparture = base.plusSeconds(660),
                    isRealtime = true,
                ),
                Departure(
                    line = "KT",
                    headsign = "Chinatown",
                    expectedDeparture = base.plusSeconds(1_020),
                    scheduledDeparture = base.plusSeconds(1_020),
                    isRealtime = false,
                ),
            ).take(limit),
        )
    }

    fun bikeShare() = BikeShareSource { config ->
        delay(FAKE_LATENCY_MS / 2)
        BikeStation(
            name = config.displayName,
            stationId = config.stationId,
            walkTime = config.walkTime,
            bikesAvailable = 4,
            ebikesAvailable = 1,
            docksAvailable = 2,
            isRenting = true,
            isReturning = true,
        )
    }

    private const val FAKE_LATENCY_MS = 400L
}

/** SAM-conversion helpers so the fakes above can stay expression-shaped. */
private fun TransitSource(
    block: suspend (StopConfig, Int) -> StopBoard,
): TransitSource = object : TransitSource {
    override suspend fun departures(stop: StopConfig, limit: Int): StopBoard = block(stop, limit)
}

private fun BikeShareSource(
    block: suspend (BikeStationConfig) -> BikeStation,
): BikeShareSource = object : BikeShareSource {
    override suspend fun station(config: BikeStationConfig): BikeStation = block(config)
}
