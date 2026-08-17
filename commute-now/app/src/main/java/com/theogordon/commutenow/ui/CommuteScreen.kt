package com.theogordon.commutenow.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.theogordon.commutenow.data.model.BikeStation
import com.theogordon.commutenow.data.model.CommuteBoard
import com.theogordon.commutenow.data.model.Departure
import com.theogordon.commutenow.data.model.Direction
import com.theogordon.commutenow.data.model.SectionState
import com.theogordon.commutenow.data.model.StopBoard
import com.theogordon.commutenow.ui.theme.CommuteNowTheme
import java.time.Duration
import java.time.Instant

@Composable
fun CommuteScreen(viewModel: CommuteViewModel, modifier: Modifier = Modifier) {
    val board by viewModel.board.collectAsStateWithLifecycle()
    val direction by viewModel.direction.collectAsStateWithLifecycle()
    val now by viewModel.clock.collectAsStateWithLifecycle()

    CommuteScreen(
        board = board,
        direction = direction,
        now = now,
        onFlipDirection = viewModel::toggleDirection,
        onRefresh = viewModel::refresh,
        modifier = modifier,
    )
}

/** Stateless half, so previews and (later) screenshot tests can drive it directly. */
@Composable
fun CommuteScreen(
    board: CommuteBoard?,
    direction: Direction,
    now: Instant,
    onFlipDirection: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier.fillMaxSize()) { insets ->
        Column(
            modifier = Modifier
                .padding(insets)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DirectionHeader(direction = direction, onFlip = onFlipDirection, onRefresh = onRefresh)

            if (board == null) {
                SectionCard(title = "Departures") { Spinner() }
                return@Column
            }

            SectionCard(title = "Departures") {
                when (val transit = board.transit) {
                    SectionState.Loading -> Spinner()
                    is SectionState.Failed -> FailureNote(transit.reason)
                    is SectionState.Ready -> transit.value.forEachIndexed { index, stop ->
                        if (index > 0) HorizontalDivider(Modifier.padding(vertical = 12.dp))
                        StopBlock(stop, now)
                    }
                }
            }

            SectionCard(title = "Bikes here") {
                DockBlock(board.originStation, DockRole.ORIGIN)
            }

            SectionCard(title = "Docks there") {
                DockBlock(board.destinationStation, DockRole.DESTINATION)
            }
        }
    }
}

@Composable
private fun DirectionHeader(direction: Direction, onFlip: () -> Unit, onRefresh: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (direction == Direction.TO_WORK) "To work" else "To home",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onFlip) { Text("Flip") }
        TextButton(onClick = onRefresh) { Text("Refresh") }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(10.dp))
            content()
        }
    }
}

@Composable
private fun StopBlock(stop: StopBoard, now: Instant) {
    Text(
        text = "${stop.stopName}  ·  ${stop.walkTime.toMinutes()} min walk",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.size(8.dp))

    if (stop.departures.isEmpty()) {
        Text("Nothing scheduled", style = MaterialTheme.typography.bodyMedium)
        return
    }

    stop.departures.forEach { departure ->
        DepartureRow(departure = departure, walkTime = stop.walkTime, now = now)
    }
}

@Composable
private fun DepartureRow(departure: Departure, walkTime: Duration, now: Instant) {
    // The central judgement of the whole screen: a departure you cannot walk to in time is not a
    // choice, it is clutter. It stays on screen — hiding it would look like a data gap — but it
    // reads as unavailable so your eye skips it.
    val catchable = departure.isCatchable(now, walkTime)
    val emphasis = if (catchable) 1f else 0.38f

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = departure.line,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary.copy(alpha = emphasis),
            modifier = Modifier.width(44.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = departure.headsign,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = emphasis),
            )
            DepartureSubtitle(departure, catchable)
        }
        Text(
            text = "${departure.minutesUntil(now)}",
            style = MaterialTheme.typography.headlineSmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = emphasis),
        )
        Text(
            text = " min",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = emphasis),
        )
    }
}

@Composable
private fun DepartureSubtitle(departure: Departure, catchable: Boolean) {
    val delayMinutes = departure.delay()?.toMinutes() ?: 0L
    val text = when {
        !catchable -> "Too soon to make it"
        !departure.isRealtime -> "Scheduled — no live data"
        delayMinutes >= 1 -> "Live · $delayMinutes min late"
        else -> "Live · on time"
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private enum class DockRole { ORIGIN, DESTINATION }

@Composable
private fun DockBlock(state: SectionState<BikeStation>, role: DockRole) {
    when (state) {
        SectionState.Loading -> Spinner()
        is SectionState.Failed -> FailureNote(state.reason)
        is SectionState.Ready -> {
            val station = state.value
            Text(
                text = "${station.name}  ·  ${station.walkTime.toMinutes()} min walk",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(8.dp))

            // Which number matters depends on which end you are at: bikes to leave with,
            // empty docks to arrive into. Showing both everywhere makes you do the thinking.
            val (headline, caption) = when (role) {
                DockRole.ORIGIN -> station.bikesAvailable to
                    "${station.ebikesAvailable} e-bike · ${station.classicBikesAvailable} classic"
                DockRole.DESTINATION -> station.docksAvailable to "open docks"
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "$headline",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            val blocked = when (role) {
                DockRole.ORIGIN -> !station.isRenting
                DockRole.DESTINATION -> !station.isReturning
            }
            if (blocked) FailureNote("Station is out of service")
        }
    }
}

@Composable
private fun Spinner() {
    CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
}

@Composable
private fun FailureNote(reason: String) {
    Text(
        text = reason,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}

@Preview(showBackground = true, heightDp = 780)
@Composable
private fun CommuteScreenPreview() {
    val now = Instant.parse("2026-08-17T08:14:00Z")
    CommuteNowTheme {
        Surface {
            CommuteScreen(
                board = previewBoard(now),
                direction = Direction.TO_WORK,
                now = now,
                onFlipDirection = {},
                onRefresh = {},
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 780, name = "Transit down, bikes fine")
@Composable
private fun CommuteScreenDegradedPreview() {
    val now = Instant.parse("2026-08-17T08:14:00Z")
    CommuteNowTheme {
        Surface {
            CommuteScreen(
                board = previewBoard(now).copy(
                    transit = SectionState.Failed<List<StopBoard>>(null, null, "Timed out after 4s"),
                ),
                direction = Direction.TO_WORK,
                now = now,
                onFlipDirection = {},
                onRefresh = {},
            )
        }
    }
}

private fun previewBoard(now: Instant): CommuteBoard {
    val walk = Duration.ofMinutes(4)
    return CommuteBoard(
        direction = Direction.TO_WORK,
        transit = SectionState.Ready(
            listOf(
                StopBoard(
                    stopName = "Church St & Duboce Ave",
                    stopCode = "13911",
                    walkTime = walk,
                    departures = listOf(
                        // Deliberately unreachable: 2 min out with a 4 min walk.
                        Departure("N", "Embarcadero", now.plusSeconds(120), now.plusSeconds(60), true),
                        Departure("N", "Embarcadero", now.plusSeconds(660), now.plusSeconds(660), true),
                        Departure("KT", "Chinatown", now.plusSeconds(1_020), now.plusSeconds(1_020), false),
                    ),
                ),
            ),
            now,
        ),
        originStation = SectionState.Ready(
            BikeStation("Duboce Park", "372", Duration.ofMinutes(3), 4, 1, 11, true, true),
            now,
        ),
        destinationStation = SectionState.Ready(
            BikeStation("2nd St & Folsom", "94", Duration.ofMinutes(2), 18, 6, 1, true, true),
            now,
        ),
    )
}
