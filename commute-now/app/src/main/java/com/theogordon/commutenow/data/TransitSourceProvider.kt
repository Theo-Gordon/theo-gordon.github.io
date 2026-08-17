package com.theogordon.commutenow.data

import com.theogordon.commutenow.data.transit.TransitSource

/**
 * Picks the [TransitSource] for a given operator id.
 *
 * A single-source app would not need this, but the seam matters: Caltrain and BART could end up
 * on different backends than Muni, and the repository should not care which.
 */
fun interface TransitSourceProvider {
    fun forOperator(operatorId: String): TransitSource
}
