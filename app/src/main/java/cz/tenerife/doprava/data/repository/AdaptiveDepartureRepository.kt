package cz.tenerife.doprava.data.repository

import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.domain.repository.DepartureRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.ZonedDateTime

/**
 * Coordinates between the hybrid live+GTFS feed ([HybridDepartureRepository]) and the
 * optional Phase 1 simulation preview ([MockDepartureRepository]).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AdaptiveDepartureRepository(
    private val gtfsDao: GtfsDao,
    private val hybridRepository: HybridDepartureRepository,
    private val mockRepository: MockDepartureRepository
) : DepartureRepository {

    private val _useSimulationFallback = MutableStateFlow(false)
    val useSimulationFallback: StateFlow<Boolean> = _useSimulationFallback.asStateFlow()

    override val dataSourceMode: DataSourceMode
        get() = if (_useSimulationFallback.value) {
            DataSourceMode.SIMULATION
        } else {
            hybridRepository.dataSourceMode
        }

    override fun observeDataSourceMode(): Flow<DataSourceMode> {
        return combine(
            gtfsDao.observeMetadata(),
            _useSimulationFallback,
            hybridRepository.observeDataSourceMode()
        ) { metadata, simFallback, hybridMode ->
            when {
                metadata != null -> hybridMode
                simFallback -> DataSourceMode.SIMULATION
                else -> DataSourceMode.OFFLINE_GTFS
            }
        }
    }

    override fun observeLastUpdated(): Flow<ZonedDateTime?> {
        return hybridRepository.observeLastUpdated()
    }

    override fun observeLastLiveUpdated(): Flow<ZonedDateTime?> {
        return hybridRepository.observeLastLiveUpdated()
    }

    override fun observeDepartures(stationId: String): Flow<List<Departure>> {
        return combine(
            gtfsDao.observeMetadata(),
            _useSimulationFallback
        ) { metadata, simFallback ->
            metadata to simFallback
        }.flatMapLatest { (metadata, simFallback) ->
            when {
                metadata != null -> hybridRepository.observeDepartures(stationId)
                simFallback -> mockRepository.observeDepartures(stationId)
                else -> flowOf(emptyList())
            }
        }
    }

    override suspend fun refreshDepartures(stationId: String) {
        if (gtfsDao.getMetadata() != null) {
            hybridRepository.refreshDepartures(stationId)
        } else if (_useSimulationFallback.value) {
            mockRepository.refreshDepartures(stationId)
        }
    }

    override suspend fun getDepartureById(stationId: String, departureId: String): Departure? {
        return if (departureId.startsWith("gtfs:") || gtfsDao.getMetadata() != null) {
            hybridRepository.getDepartureById(stationId, departureId)
        } else {
            mockRepository.getDepartureById(stationId, departureId)
        }
    }

    fun enableSimulationPreview(enabled: Boolean) {
        _useSimulationFallback.value = enabled
    }
}
