package cz.tenerife.doprava.data.repository

import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.data.remote.LiveStopSnapshot
import cz.tenerife.doprava.data.remote.TitsaLiveDataSource
import cz.tenerife.doprava.domain.repository.DepartureRepository
import cz.tenerife.doprava.domain.station.StationRegistry
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import java.time.ZonedDateTime

/**
 * Combines the offline Room GTFS timetable ([GtfsDepartureRepository]) with live scraped
 * TITSA arrival countdowns ([TitsaLiveDataSource]).
 *
 * - On live fetch success: merges live delays and displays [DataSourceMode.LIVE_TITSA] ("Živě").
 * - On network/scraping failure: silently falls back to [DataSourceMode.OFFLINE_GTFS] without errors.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class HybridDepartureRepository(
    private val gtfsRepository: GtfsDepartureRepository,
    private val liveDataSource: TitsaLiveDataSource,
    private val stationRegistry: StationRegistry
) : DepartureRepository {

    private val snapshotsByStation = MutableStateFlow<Map<String, LiveStopSnapshot>>(emptyMap())
    private val activeMode = MutableStateFlow(DataSourceMode.OFFLINE_GTFS)
    private val lastLiveUpdated = MutableStateFlow<ZonedDateTime?>(null)

    override val dataSourceMode: DataSourceMode
        get() = activeMode.value

    override fun observeDataSourceMode(): Flow<DataSourceMode> = activeMode

    override fun observeLastUpdated(): Flow<ZonedDateTime?> = gtfsRepository.observeLastUpdated()

    override fun observeLastLiveUpdated(): Flow<ZonedDateTime?> = lastLiveUpdated

    override fun observeDepartures(stationId: String): Flow<List<Departure>> {
        return gtfsRepository.observeDepartures(stationId).flatMapLatest { gtfsDepartures ->
            snapshotsByStation.combine(activeMode) { snapshots, mode ->
                val snapshot = if (mode == DataSourceMode.LIVE_TITSA) {
                    snapshots[stationId]
                } else {
                    null
                }
                LiveDelayMatcher.merge(gtfsDepartures, snapshot)
            }
        }
    }

    override suspend fun refreshDepartures(stationId: String) {
        gtfsRepository.refreshDepartures(stationId)

        val station = stationRegistry.getStationById(stationId)
        if (station == null) {
            activeMode.value = DataSourceMode.OFFLINE_GTFS
            return
        }

        val discoveredStopIds = gtfsRepository.resolveLiveStopCodes(station)
        val resolvedStation = if (discoveredStopIds.isNotEmpty()) {
            station.copy(titsaStopIds = discoveredStopIds)
        } else {
            station
        }

        val liveResult = liveDataSource.fetchLiveDepartures(resolvedStation)
        val snapshot = liveResult.getOrNull()

        if (snapshot != null && snapshot.estimates.isNotEmpty()) {
            val updated = snapshotsByStation.value.toMutableMap()
            updated[stationId] = snapshot
            snapshotsByStation.value = updated
            lastLiveUpdated.value = snapshot.fetchedAt
            activeMode.value = DataSourceMode.LIVE_TITSA
        } else {
            val updated = snapshotsByStation.value.toMutableMap()
            updated.remove(stationId)
            snapshotsByStation.value = updated
            activeMode.value = DataSourceMode.OFFLINE_GTFS
        }
    }

    override suspend fun getDepartureById(stationId: String, departureId: String): Departure? {
        val baseDetail = gtfsRepository.getDepartureById(stationId, departureId) ?: return null
        val snapshot = if (activeMode.value == DataSourceMode.LIVE_TITSA) {
            snapshotsByStation.value[stationId]
        } else {
            null
        }
        return LiveDelayMatcher.applyLiveToDetail(baseDetail, snapshot)
    }
}
