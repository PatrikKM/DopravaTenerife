package cz.tenerife.doprava.domain.repository

import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.Departure
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.ZonedDateTime

/**
 * Clean abstraction for departure feeds.
 * Supports swapping or combining Mock simulation, offline Room GTFS, and future live TITSA scraping.
 */
interface DepartureRepository {
    val dataSourceMode: DataSourceMode

    fun observeDataSourceMode(): Flow<DataSourceMode> = flowOf(dataSourceMode)
    fun observeLastUpdated(): Flow<ZonedDateTime?> = flowOf(null)
    fun observeLastLiveUpdated(): Flow<ZonedDateTime?> = flowOf(null)

    fun observeDepartures(stationId: String): Flow<List<Departure>>
    suspend fun refreshDepartures(stationId: String)
    suspend fun getDepartureById(stationId: String, departureId: String): Departure?
}
