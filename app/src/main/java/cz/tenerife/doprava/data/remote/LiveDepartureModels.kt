package cz.tenerife.doprava.data.remote

import cz.tenerife.doprava.core.model.StationConfig
import java.time.ZonedDateTime

/**
 * Single real-time arrival/departure countdown scraped from TITSA's public web pages.
 */
data class LiveDepartureEstimate(
    val lineNumber: String,
    val destination: String,
    val minutesUntilDeparture: Int,
    val isImminent: Boolean = false,
    val stopId: String,
    val rawCountdownText: String? = null
)

/**
 * Snapshot of live estimates fetched for a station at [fetchedAt].
 */
data class LiveStopSnapshot(
    val stopId: String,
    val fetchedAt: ZonedDateTime,
    val estimates: List<LiveDepartureEstimate>,
    val sourceUrl: String
)

/**
 * Clean abstraction for fetching live TITSA departure estimates without API keys.
 */
interface TitsaLiveDataSource {
    suspend fun fetchLiveDepartures(station: StationConfig): Result<LiveStopSnapshot>
}
