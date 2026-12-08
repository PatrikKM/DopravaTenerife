package cz.tenerife.doprava.data.repository

import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.core.model.DepartureTag
import cz.tenerife.doprava.core.model.LineType
import cz.tenerife.doprava.core.model.RouteStop
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.model.StopRole
import cz.tenerife.doprava.core.model.TagCategory
import cz.tenerife.doprava.core.model.UpcomingTrip
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.domain.repository.DepartureRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import cz.tenerife.doprava.domain.station.StationRegistry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Realistic Phase 1 simulation data source for Tenerife TITSA departures.
 * Anchors all departure schedules to [CanaryClock] so countdowns and stop timelines
 * remain coherent at any time of day and on manual refresh.
 */
class MockDepartureRepository(
    private val stationRegistry: StationRegistry,
    private val canaryClock: CanaryClock
) : DepartureRepository {

    override val dataSourceMode: DataSourceMode = DataSourceMode.SIMULATION

    private val departuresByStation = MutableStateFlow<Map<String, List<Departure>>>(
        buildAllStationsSchedule()
    )

    override fun observeDepartures(stationId: String): Flow<List<Departure>> {
        return departuresByStation.map { map ->
            map[stationId].orEmpty()
        }
    }

    override suspend fun refreshDepartures(stationId: String) {
        val currentMap = departuresByStation.value.toMutableMap()
        val station = stationRegistry.getStationById(stationId)
        if (station != null) {
            currentMap[stationId] = buildDeparturesForStation(station)
            departuresByStation.value = currentMap
        }
    }

    override suspend fun getDepartureById(stationId: String, departureId: String): Departure? {
        return departuresByStation.value[stationId]?.firstOrNull { it.id == departureId }
    }

    private fun buildAllStationsSchedule(): Map<String, List<Departure>> {
        return stationRegistry.getStations().associate { station ->
            station.id to buildDeparturesForStation(station)
        }
    }

    private fun buildDeparturesForStation(station: StationConfig): List<Departure> {
        if (station.id != DefaultStationRegistry.SANTA_CRUZ_ID) {
            // Phase 1 provides mock timetable data for Intercambiador Sta. Cruz (TITSA 9181).
            // Additional registered stations cleanly surface an empty state until GTFS/live data is added.
            return emptyList()
        }

        val anchorTime = canaryClock.now().truncatedTo(ChronoUnit.MINUTES)
        val templates = santaCruzLineTemplates(station)

        return templates
            .map { spec -> buildDeparture(station, anchorTime, spec) }
            .sortedBy { it.estimatedDeparture }
    }

    private fun buildDeparture(
        station: StationConfig,
        anchorTime: ZonedDateTime,
        spec: LineSpec
    ): Departure {
        val primaryDeparture = anchorTime.plusMinutes(spec.initialOffsetMinutes)
        val primaryStops = buildStops(
            scheduledDeparture = primaryDeparture,
            delayMinutes = spec.delayMinutes,
            stopSpecs = spec.stops
        )

        val upcomingTrips = spec.upcomingOffsetsFromPrimary.mapIndexed { index, (extraMin, tripDelay) ->
            val tripDeparture = primaryDeparture.plusMinutes(extraMin)
            val tripStops = buildStops(
                scheduledDeparture = tripDeparture,
                delayMinutes = tripDelay,
                stopSpecs = spec.stops
            )
            UpcomingTrip(
                tripId = "${spec.id}_next_${index + 1}",
                scheduledDeparture = tripDeparture,
                delayMinutes = tripDelay,
                stops = tripStops,
                isLiveTracked = true
            )
        }

        val durationMinutes = spec.stops.last().offsetMinutes

        return Departure(
            id = spec.id,
            stationId = station.id,
            lineNumber = spec.lineNumber,
            lineColorHex = spec.lineColorHex,
            originStationName = station.stationName,
            destination = spec.destination,
            platform = spec.platform,
            platformLabel = station.resolvePlatformLabel(spec.platform),
            scheduledDeparture = primaryDeparture,
            delayMinutes = spec.delayMinutes,
            travelDurationMinutes = durationMinutes,
            tags = spec.tags,
            operatorNote = spec.operatorNote,
            lineType = spec.lineType,
            tariffZone = spec.tariffZone,
            isWheelchairAccessible = true,
            isLiveTracked = true,
            stops = primaryStops,
            upcomingTrips = upcomingTrips
        )
    }

    private fun buildStops(
        scheduledDeparture: ZonedDateTime,
        delayMinutes: Int,
        stopSpecs: List<StopSpec>
    ): List<RouteStop> {
        val positiveDelay = delayMinutes.coerceAtLeast(0).toLong()
        return stopSpecs.mapIndexed { index, stop ->
            val scheduled = scheduledDeparture.plusMinutes(stop.offsetMinutes.toLong())
            val estimated = scheduled.plusMinutes(positiveDelay)
            val role = when (index) {
                0 -> StopRole.ORIGIN
                stopSpecs.lastIndex -> StopRole.DESTINATION
                else -> StopRole.INTERMEDIATE
            }
            RouteStop(
                stopId = stop.code,
                titsaStopCode = stop.code,
                name = stop.name,
                scheduledTime = scheduled,
                estimatedTime = estimated,
                role = role,
                platform = stop.platform,
                note = stop.note
            )
        }
    }

    private fun santaCruzLineTemplates(station: StationConfig): List<LineSpec> {
        val originName = station.stationName
        val originCode = station.titsaStopIds.firstOrNull() ?: "9181"

        return listOf(
            LineSpec(
                id = "sc_014",
                lineNumber = "014",
                lineColorHex = 0xFF16A34A,
                destination = "La Laguna (Intercambiador)",
                platform = "2",
                initialOffsetMinutes = 4,
                delayMinutes = 0,
                lineType = LineType.METROPOLITAN,
                tariffZone = "Zóna Metropolitana",
                tags = listOf(
                    DepartureTag("t_014_metro", "Metropolitní", TagCategory.CUSTOM),
                    DepartureTag("t_014_access", "Nízkopodlažní", TagCategory.ACCESSIBILITY)
                ),
                stops = listOf(
                    StopSpec(originCode, originName, 0, platform = "Dársena 2"),
                    StopSpec("9183", "Tres de Mayo", 3),
                    StopSpec("9187", "Avda. Reyes Católicos", 6),
                    StopSpec("9194", "Cruz del Señor", 9),
                    StopSpec("9201", "Cuesta Piedra", 13),
                    StopSpec("9210", "La Cuesta (Plaza)", 17),
                    StopSpec("2604", "Hospital Universitario", 21),
                    StopSpec("2611", "Campus Guajara", 24),
                    StopSpec("2618", "Padre Anchieta", 28),
                    StopSpec("2625", "Intercambiador La Laguna", 31, platform = "Dársena 1")
                ),
                upcomingOffsetsFromPrimary = listOf(
                    12L to 0,
                    24L to 2,
                    36L to 0,
                    48L to 0,
                    60L to 1
                )
            ),
            LineSpec(
                id = "sc_910",
                lineNumber = "910",
                lineColorHex = 0xFF0284C7,
                destination = "Playa de Las Teresitas",
                platform = "31",
                initialOffsetMinutes = 6,
                delayMinutes = 2,
                lineType = LineType.URBAN,
                tariffZone = "Zóna Santa Cruz",
                tags = listOf(
                    DepartureTag("t_910_beach", "Pobřežní trasa", TagCategory.CUSTOM),
                    DepartureTag("t_910_access", "Bezbariérový", TagCategory.ACCESSIBILITY)
                ),
                stops = listOf(
                    StopSpec(originCode, originName, 0, platform = "Dársena 31"),
                    StopSpec("9121", "Plaza de España", 4),
                    StopSpec("9126", "Avda. Francisco La Roche", 7),
                    StopSpec("9134", "Muelle Norte", 10),
                    StopSpec("9142", "Valleseco", 14),
                    StopSpec("9149", "María Jiménez", 17),
                    StopSpec("9156", "Cueva Bermeja", 20),
                    StopSpec("9163", "San Andrés (Centro)", 23),
                    StopSpec("9170", "Playa de Las Teresitas", 27)
                ),
                upcomingOffsetsFromPrimary = listOf(
                    15L to 0,
                    30L to 3,
                    45L to 0,
                    60L to 0,
                    75L to 2
                )
            ),
            LineSpec(
                id = "sc_020",
                lineNumber = "020",
                lineColorHex = 0xFFD97706,
                destination = "La Laguna – Express",
                platform = "5",
                initialOffsetMinutes = 7,
                delayMinutes = 3,
                lineType = LineType.EXPRESS,
                tariffZone = "Zóna Metropolitana",
                tags = listOf(
                    DepartureTag("t_020_exp", "Express", TagCategory.SERVICE_TYPE),
                    DepartureTag("t_020_tf5", "Přes TF-5", TagCategory.TARIFF_ZONE)
                ),
                operatorNote = "Přímý spoj po dálnici TF-5 bez mezizastávek",
                stops = listOf(
                    StopSpec(originCode, originName, 0, platform = "Dársena 5"),
                    StopSpec("9184", "Avda. Benito Pérez Armas", 4),
                    StopSpec("9250", "Hospital Universitario (TF-5)", 11),
                    StopSpec("2612", "Campus Guajara (TF-5)", 14),
                    StopSpec("2625", "Intercambiador La Laguna", 19, platform = "Dársena 2")
                ),
                upcomingOffsetsFromPrimary = listOf(
                    15L to 1,
                    30L to 0,
                    45L to 4,
                    60L to 0,
                    75L to 0
                )
            ),
            LineSpec(
                id = "sc_102",
                lineNumber = "102",
                lineColorHex = 0xFF0D9488,
                destination = "Puerto de la Cruz",
                platform = "14",
                initialOffsetMinutes = 12,
                delayMinutes = 0,
                lineType = LineType.EXPRESS,
                tariffZone = "Severní Tenerife",
                tags = listOf(
                    DepartureTag("t_102_exp", "Express", TagCategory.SERVICE_TYPE),
                    DepartureTag("t_102_wifi", "Wi-Fi na palubě", TagCategory.CUSTOM)
                ),
                stops = listOf(
                    StopSpec(originCode, originName, 0, platform = "Dársena 14"),
                    StopSpec("2625", "Intercambiador La Laguna", 15),
                    StopSpec("2691", "Aeropuerto Tenerife Norte (TFN)", 22),
                    StopSpec("4112", "El Sauzal (TF-5)", 30),
                    StopSpec("4208", "Santa Úrsula (Enlace)", 36),
                    StopSpec("4305", "La Orotava (Enlace TF-5)", 41),
                    StopSpec("4410", "Botánico (Puerto de la Cruz)", 47),
                    StopSpec("4425", "Estación Puerto de la Cruz", 53, platform = "Dársena 4")
                ),
                upcomingOffsetsFromPrimary = listOf(
                    25L to 0,
                    50L to 2,
                    75L to 0,
                    100L to 0,
                    125L to 3
                )
            ),
            LineSpec(
                id = "sc_110",
                lineNumber = "110",
                lineColorHex = 0xFFDC2626,
                destination = "Costa Adeje – Express",
                platform = "22",
                initialOffsetMinutes = 15,
                delayMinutes = 8,
                lineType = LineType.EXPRESS,
                tariffZone = "Jižní Tenerife",
                tags = listOf(
                    DepartureTag("t_110_exp", "Express", TagCategory.SERVICE_TYPE),
                    DepartureTag("t_110_tf1", "Dálnice TF-1", TagCategory.OPERATOR_NOTE)
                ),
                operatorNote = "Zahuštěný provoz na dálnici TF-1 u Güímaru",
                stops = listOf(
                    StopSpec(originCode, originName, 0, platform = "Dársena 22"),
                    StopSpec("9182", "Avda. Marítima (Výjezd TF-1)", 5),
                    StopSpec("6104", "San Isidro (Enlace TF-1)", 42),
                    StopSpec("7110", "Los Cristianos (Tf-1)", 56),
                    StopSpec("7164", "Estación Costa Adeje", 65, platform = "Dársena 10")
                ),
                upcomingOffsetsFromPrimary = listOf(
                    30L to 4,
                    60L to 0,
                    90L to 2,
                    120L to 0,
                    150L to 6
                )
            ),
            LineSpec(
                id = "sc_905",
                lineNumber = "905",
                lineColorHex = 0xFF7C3AED,
                destination = "Ofra (Las Retamas)",
                platform = "26",
                initialOffsetMinutes = 18,
                delayMinutes = 0,
                lineType = LineType.URBAN,
                tariffZone = "Zóna Santa Cruz",
                tags = listOf(
                    DepartureTag("t_905_urban", "Městská", TagCategory.CUSTOM),
                    DepartureTag("t_905_access", "Nízkopodlažní", TagCategory.ACCESSIBILITY)
                ),
                stops = listOf(
                    StopSpec(originCode, originName, 0, platform = "Dársena 26"),
                    StopSpec("9203", "La Salle", 4),
                    StopSpec("9215", "Tomé Cano", 8),
                    StopSpec("9228", "Príncipes de España", 12),
                    StopSpec("9239", "César Casariego", 16),
                    StopSpec("9247", "Hospital Ntra. Sra. de Candelaria", 20),
                    StopSpec("9261", "Ofra (Las Retamas)", 25)
                ),
                upcomingOffsetsFromPrimary = listOf(
                    20L to 0,
                    40L to 1,
                    60L to 0,
                    80L to 0,
                    100L to 2
                )
            )
        )
    }

    private data class StopSpec(
        val code: String,
        val name: String,
        val offsetMinutes: Int,
        val platform: String? = null,
        val note: String? = null
    )

    private data class LineSpec(
        val id: String,
        val lineNumber: String,
        val lineColorHex: Long,
        val destination: String,
        val platform: String,
        val initialOffsetMinutes: Long,
        val delayMinutes: Int,
        val lineType: LineType,
        val tariffZone: String,
        val tags: List<DepartureTag>,
        val operatorNote: String? = null,
        val stops: List<StopSpec>,
        val upcomingOffsetsFromPrimary: List<Pair<Long, Int>>
    )
}
