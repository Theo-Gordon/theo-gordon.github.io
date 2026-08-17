package com.theogordon.commutenow.data.settings

import java.time.Duration
import java.time.LocalTime

/** One stop you actually use, plus how long it takes you to reach it on foot. */
data class StopConfig(
    /** 511 operator id, e.g. "SF" for Muni, "BA" for BART, "CT" for Caltrain. */
    val operatorId: String,
    val stopCode: String,
    val displayName: String,
    val walkTime: Duration,
    /** Only show these lines. Empty means show everything calling at the stop. */
    val lines: Set<String> = emptySet(),
)

data class BikeStationConfig(
    val stationId: String,
    val displayName: String,
    val walkTime: Duration,
)

/** One end of the commute: the stops and the dock you'd use when starting from here. */
data class Endpoint(
    val label: String,
    val stops: List<StopConfig>,
    val bikeStation: BikeStationConfig?,
)

/**
 * The whole configuration. There is no account and no server — this lives in DataStore on the
 * device, and the app is useless until it is filled in.
 */
data class CommuteSettings(
    val home: Endpoint,
    val work: Endpoint,
    /**
     * GBFS auto-discovery URL for your city's system. Find yours in MobilityData's catalog:
     * https://github.com/MobilityData/gbfs/blob/master/systems.csv
     */
    val gbfsDiscoveryUrl: String,
    /** Before this, the board assumes you are heading to work. */
    val morningEndsAt: LocalTime = LocalTime.of(12, 0),
) {
    companion object {
        /**
         * Placeholder so the app renders something on first launch. The stop codes are not real;
         * setup has to replace them. Bay Wheels is the reference GBFS system (system_id lyft_bay).
         */
        val PLACEHOLDER = CommuteSettings(
            home = Endpoint(
                label = "Home",
                stops = listOf(
                    StopConfig(
                        operatorId = "SF",
                        stopCode = "00000",
                        displayName = "Set your home stop",
                        walkTime = Duration.ofMinutes(4),
                    ),
                ),
                bikeStation = BikeStationConfig("0", "Set your home dock", Duration.ofMinutes(3)),
            ),
            work = Endpoint(
                label = "Work",
                stops = listOf(
                    StopConfig(
                        operatorId = "SF",
                        stopCode = "00000",
                        displayName = "Set your work stop",
                        walkTime = Duration.ofMinutes(6),
                    ),
                ),
                bikeStation = BikeStationConfig("0", "Set your work dock", Duration.ofMinutes(2)),
            ),
            gbfsDiscoveryUrl = "https://gbfs.lyftbikes.com/gbfs/2.3/gbfs.json",
        )
    }
}
