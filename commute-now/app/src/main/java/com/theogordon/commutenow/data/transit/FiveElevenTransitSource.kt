package com.theogordon.commutenow.data.transit

import com.theogordon.commutenow.data.model.StopBoard
import com.theogordon.commutenow.data.settings.StopConfig

/**
 * 511 SF Bay implementation of [TransitSource], backed by the SIRI StopMonitoring endpoint.
 *
 *     GET https://api.511.org/transit/StopMonitoring
 *         ?api_key=<key>&agency=<operatorId>&stopCode=<stopCode>&format=json
 *
 * Three things to get right when this is filled in (all covered in DESIGN.md):
 *
 *  1. The response body is gzipped and carries a UTF-8 BOM. `String(bytes, UTF_8)` leaves the
 *     BOM on the front and kotlinx.serialization then fails on the leading `﻿`. Strip it.
 *  2. `MonitoredStopVisit` is a *list* per stop, but a single visit is not always wrapped in a
 *     JSON array by every operator. Parse leniently.
 *  3. `ExpectedDepartureTime` is absent for scheduled-only vehicles; fall back to
 *     `AimedDepartureTime` and mark the departure `isRealtime = false` rather than dropping it.
 *
 * The key is quota-limited per account, which is the whole reason for the caching rules in
 * [com.theogordon.commutenow.data.CommuteRepository] — check your current quota on 511's
 * developer page before tightening the refresh interval.
 */
class FiveElevenTransitSource(
    private val apiKey: String,
) : TransitSource {

    override suspend fun departures(stop: StopConfig, limit: Int): StopBoard {
        TODO("Scaffold: implement against api.511.org/transit/StopMonitoring — see KDoc above")
    }

    companion object {
        const val BASE_URL = "https://api.511.org/transit/"
    }
}
