package com.theogordon.commutenow.data.bikeshare

import com.theogordon.commutenow.data.model.BikeStation
import com.theogordon.commutenow.data.settings.BikeStationConfig

/**
 * GBFS implementation of [BikeShareSource]. No API key, no account, no cost — GBFS is a public
 * feed that essentially every bike share system publishes.
 *
 * Fetch order from the auto-discovery URL:
 *
 *  - `gbfs.json`               -> language-keyed index of the other feed URLs. Read once per
 *                                 launch; the URLs are stable enough to cache for a day.
 *  - `station_information.json`-> names, coordinates, capacity. Effectively static; cache long.
 *  - `station_status.json`     -> the live counts. Honour the feed's own `ttl` field rather than
 *                                 inventing a refresh interval.
 *
 * Version handling: Bay Wheels publishes GBFS 2.3, where dockless vehicles live in
 * `free_bike_status.json`. GBFS 3.0 renamed that to `vehicle_status.json` and restructured
 * `name` into a localized array. Read `version` from the discovery document and branch, rather
 * than assuming — systems migrate on their own schedule.
 *
 * E-bike counts come from `vehicle_types_available` in 2.3+; when a feed omits it, report the
 * total only and leave the e-bike figure at zero rather than guessing.
 */
class GbfsBikeShareSource(
    private val discoveryUrl: String,
) : BikeShareSource {

    override suspend fun station(config: BikeStationConfig): BikeStation {
        TODO("Scaffold: implement GBFS discovery + station_status — see KDoc above")
    }
}
