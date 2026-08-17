package com.theogordon.commutenow.data

import com.theogordon.commutenow.data.bikeshare.BikeShareSource
import com.theogordon.commutenow.data.model.BikeStation
import com.theogordon.commutenow.data.model.CommuteBoard
import com.theogordon.commutenow.data.model.Direction
import com.theogordon.commutenow.data.model.SectionState
import com.theogordon.commutenow.data.model.StopBoard
import com.theogordon.commutenow.data.settings.Endpoint
import com.theogordon.commutenow.data.settings.SettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import java.time.Instant

/**
 * Assembles the board from the two independent sources.
 *
 * The shape here is the whole point of the app: transit and bike share are fetched concurrently
 * and each section is emitted the moment it resolves, so a slow 511 response never holds up the
 * dock counts. Nothing waits for everything.
 */
class CommuteRepository(
    private val settingsStore: SettingsStore,
    private val transitSource: TransitSourceProvider,
    private val bikeShareSource: BikeShareSource,
    private val now: () -> Instant = Instant::now,
) {
    /**
     * Emits a board immediately (loading, or the cache once caching lands), then a new one per
     * section as it arrives. Collect this for the lifetime of the screen.
     */
    fun board(direction: Direction): Flow<CommuteBoard> = channelFlow {
        val settings = settingsStore.settings.first()
        val origin = if (direction == Direction.TO_WORK) settings.home else settings.work
        val destination = if (direction == Direction.TO_WORK) settings.work else settings.home

        var board = CommuteBoard(
            direction = direction,
            transit = SectionState.Loading,
            originStation = SectionState.Loading,
            destinationStation = SectionState.Loading,
        )
        send(board)

        // Guards the read-modify-write; the three fetches finish in any order.
        val lock = Mutex()
        suspend fun publish(update: (CommuteBoard) -> CommuteBoard) {
            lock.withLock {
                board = update(board)
                send(board)
            }
        }

        launch {
            val state = fetchTransit(origin)
            publish { it.copy(transit = state) }
        }
        launch {
            val state = fetchStation(origin)
            publish { it.copy(originStation = state) }
        }
        launch {
            val state = fetchStation(destination)
            publish { it.copy(destinationStation = state) }
        }
    }

    private suspend fun fetchTransit(endpoint: Endpoint): SectionState<List<StopBoard>> =
        // Cache plumbing lands with the DataStore work; until then a failure is just a failure.
        section {
            coroutineScope {
                endpoint.stops
                    .map { stop -> async { transitSource.forOperator(stop.operatorId).departures(stop) } }
                    .awaitAll()
            }
        }

    private suspend fun fetchStation(endpoint: Endpoint): SectionState<BikeStation> {
        val config = endpoint.bikeStation
            ?: return SectionState.Failed<BikeStation>(null, null, "No dock configured for ${endpoint.label}")
        return section { bikeShareSource.station(config) }
    }

    /**
     * Runs one section's fetch under the timeout and turns any failure into [SectionState.Failed].
     *
     * The ordering of the catch blocks is load-bearing: a timeout arrives as a
     * [TimeoutCancellationException], which *is* a [CancellationException]. Catching the general
     * case first would swallow real cancellation too, and the caller would then try to send on a
     * closed channel.
     */
    private suspend fun <T> section(fetch: suspend () -> T): SectionState<T> =
        try {
            SectionState.Ready(withTimeout(FETCH_TIMEOUT_MS) { fetch() }, now())
        } catch (timeout: TimeoutCancellationException) {
            SectionState.Failed<T>(null, null, "Timed out after ${FETCH_TIMEOUT_MS / 1000}s")
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            SectionState.Failed<T>(null, null, failure.describe())
        }

    private fun Throwable.describe(): String = message?.takeIf { it.isNotBlank() } ?: "Couldn't refresh"

    companion object {
        /**
         * Hard ceiling per section. A glance screen that spins for six seconds has already
         * failed at its one job — better to show stale numbers and say so.
         */
        const val FETCH_TIMEOUT_MS = 4_000L
    }
}
