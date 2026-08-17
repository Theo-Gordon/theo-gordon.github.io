package com.theogordon.commutenow

import com.theogordon.commutenow.data.CommuteRepository
import com.theogordon.commutenow.data.TransitSourceProvider
import com.theogordon.commutenow.data.bikeshare.BikeShareSource
import com.theogordon.commutenow.data.model.BikeStation
import com.theogordon.commutenow.data.model.Direction
import com.theogordon.commutenow.data.model.SectionState
import com.theogordon.commutenow.data.model.StopBoard
import com.theogordon.commutenow.data.settings.BikeStationConfig
import com.theogordon.commutenow.data.settings.InMemorySettingsStore
import com.theogordon.commutenow.data.settings.StopConfig
import com.theogordon.commutenow.data.transit.TransitSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class CommuteRepositoryTest {

    private val now = Instant.parse("2026-08-17T08:00:00Z")

    private fun stationSource(behaviour: suspend () -> BikeStation) = object : BikeShareSource {
        override suspend fun station(config: BikeStationConfig) = behaviour()
    }

    private fun okStation() = BikeStation(
        name = "Dock", stationId = "1", walkTime = Duration.ofMinutes(2),
        bikesAvailable = 5, ebikesAvailable = 2, docksAvailable = 7,
        isRenting = true, isReturning = true,
    )

    private fun transitSource(behaviour: suspend () -> StopBoard) = TransitSourceProvider {
        object : TransitSource {
            override suspend fun departures(stop: StopConfig, limit: Int) = behaviour()
        }
    }

    private fun okStopBoard() = StopBoard(
        stopName = "Stop", stopCode = "1", walkTime = Duration.ofMinutes(4), departures = emptyList(),
    )

    @Test
    fun `a failing transit source does not take down bike share`() = runTest {
        val repository = CommuteRepository(
            settingsStore = InMemorySettingsStore(),
            transitSource = transitSource { error("511 is down") },
            bikeShareSource = stationSource { okStation() },
            now = { now },
        )

        val final = repository.board(Direction.TO_WORK).toList().last()

        assertTrue(final.transit is SectionState.Failed)
        assertTrue(final.originStation is SectionState.Ready)
        assertTrue(final.destinationStation is SectionState.Ready)
        assertEquals("511 is down", (final.transit as SectionState.Failed).reason)
    }

    @Test
    fun `a section that overruns the timeout fails without blocking the others`() = runTest {
        val repository = CommuteRepository(
            settingsStore = InMemorySettingsStore(),
            transitSource = transitSource {
                delay(CommuteRepository.FETCH_TIMEOUT_MS + 1_000)
                okStopBoard()
            },
            bikeShareSource = stationSource { okStation() },
            now = { now },
        )

        val final = repository.board(Direction.TO_WORK).toList().last()

        assertTrue(final.transit is SectionState.Failed)
        assertTrue((final.transit as SectionState.Failed).reason.contains("Timed out"))
        assertTrue(final.originStation is SectionState.Ready)
    }

    @Test
    fun `sections are emitted as they land, not all at once`() = runTest {
        val repository = CommuteRepository(
            settingsStore = InMemorySettingsStore(),
            transitSource = transitSource { delay(1_000); okStopBoard() },
            bikeShareSource = stationSource { okStation() },
            now = { now },
        )

        val emissions = repository.board(Direction.TO_WORK).toList()

        // One initial all-loading board plus one per section: nothing waits for everything.
        assertEquals(4, emissions.size)
        assertTrue(emissions.first().transit is SectionState.Loading)
        assertTrue(emissions.last().transit is SectionState.Ready)
    }
}
