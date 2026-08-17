package com.theogordon.commutenow.data.bikeshare

import com.theogordon.commutenow.data.model.BikeStation
import com.theogordon.commutenow.data.settings.BikeStationConfig

/** Live dock and vehicle counts for one bike share station. */
interface BikeShareSource {
    suspend fun station(config: BikeStationConfig): BikeStation
}
