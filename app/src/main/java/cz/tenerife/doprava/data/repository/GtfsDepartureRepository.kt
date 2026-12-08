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
import cz.tenerife.doprava.data.gtfs.GtfsCalendarEvaluator
import cz.tenerife.doprava.data.gtfs.GtfsTimeParser
import cz.tenerife.doprava.data.gtfs.StopGroupingHelper
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import cz.tenerife.doprava.data.local.gtfs.RawGtfsDepartureRow
import cz.tenerife.doprava.data.local.gtfs.RawTripStopRow
import cz.tenerife.doprava.domain.repository.DepartureRepository
import cz.tenerife.doprava.domain.station.StationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Offline [DepartureRepository] querying real TITSA GTFS timetables from Room SQLite.
 * Evaluates `calendar_dates.txt` + `calendar.txt` in `Atlantic/Canary` timezone,
 * handles post-midnight GTFS service times (>= 24:00:00), and maps parent/child station stops.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class GtfsDepartureRepository(
    private val gtfsDao: GtfsDao,
    private val stationRegistry: StationRegistry,
    private val canaryClock: CanaryClock
) : DepartureRepository {

    override val dataSourceMode: DataSourceMode = DataSourceMode.OFFLINE_GTFS

    private val refreshTick = MutableStateFlow(0)

    override fun observeLastUpdated(): Flow<ZonedDateTime?> {
        return gtfsDao.observeMetadata().map { metadata ->
            metadata?.lastUpdatedEpochMillis?.let { millis ->
                ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), canaryClock.zoneId)
            }
        }
    }

    override fun observeDepartures(stationId: String): Flow<List<Departure>> {
        return combine(
            gtfsDao.observeMetadata(),
            refreshTick
        ) { metadata, _ ->
            metadata
        }.mapLatest { metadata ->
            if (metadata == null) {
                emptyList()
            } else {
                queryUpcomingBoardDepartures(stationId)
            }
        }.flowOn(Dispatchers.IO)
    }

    override suspend fun refreshDepartures(stationId: String) {
        refreshTick.value += 1
    }

    override suspend fun getDepartureById(stationId: String, departureId: String): Departure? {
        return withContext(Dispatchers.IO) {
            val parsed = parseDepartureId(departureId) ?: return@withContext null
            val station = stationRegistry.getStationById(stationId) ?: return@withContext null

            val row = gtfsDao.getTripDepartureRow(
                tripId = parsed.tripId,
                stopSequence = parsed.stopSequence
            ) ?: return@withContext null

            val stopRows = gtfsDao.getFullTripStops(tripId = parsed.tripId)
            if (stopRows.isEmpty()) return@withContext null

            val zoneId = canaryClock.zoneId
            val stops = mapFullTripStopRows(
                serviceDate = parsed.serviceDate,
                stopRows = stopRows,
                boardingStopSequence = parsed.stopSequence,
                zoneId = zoneId
            )
            val resolvedStopIds = resolveStationStopIds(station)
            val upcomingResult = loadNextFiveTrips(
                station = station,
                stationStopIds = resolvedStopIds.ifEmpty { listOf(row.stopId) },
                baseRow = row,
                baseServiceDate = parsed.serviceDate
            )

            mapRowToDeparture(
                station = station,
                serviceDate = parsed.serviceDate,
                row = row,
                stops = stops,
                upcomingTrips = upcomingResult.trips,
                isLastTripOfDay = upcomingResult.isLastTripOfDay
            )
        }
    }

    private suspend fun queryUpcomingBoardDepartures(stationId: String): List<Departure> {
        val station = stationRegistry.getStationById(stationId) ?: return emptyList()
        val stopIds = resolveStationStopIds(station)
        if (stopIds.isEmpty()) return emptyList()

        val zoneId = canaryClock.zoneId
        val now = canaryClock.now().withZoneSameInstant(zoneId)
        val today = now.toLocalDate()
        val yesterday = today.minusDays(1)
        val tomorrow = today.plusDays(1)
        val currentSecondsOfDay = now.toLocalTime().toSecondOfDay()
        val minDisplayTime = now.minusMinutes(1)

        val candidates = ArrayList<Pair<LocalDate, RawGtfsDepartureRow>>()

        // 1. Yesterday's service day running past midnight (24:00:00+)
        if (currentSecondsOfDay < 6 * 3600) {
            val yesterdayServices = getActiveServices(yesterday)
            if (yesterdayServices.isNotEmpty()) {
                val minYesterdaySec = (86_400 + currentSecondsOfDay - 60).coerceAtLeast(86_400)
                val rows = queryDeparturesChunked(
                    stopIds = stopIds,
                    serviceIds = yesterdayServices,
                    minDepartureSeconds = minYesterdaySec,
                    maxDepartureSeconds = 86_400 * 2,
                    limit = BOARD_QUERY_LIMIT
                )
                rows.forEach { candidates.add(yesterday to it) }
            }
        }

        // 2. Today's service day (including today's post-midnight trips >= 24:00:00)
        val todayServices = getActiveServices(today)
        if (todayServices.isNotEmpty()) {
            val minTodaySec = (currentSecondsOfDay - 60).coerceAtLeast(0)
            val rows = queryDeparturesChunked(
                stopIds = stopIds,
                serviceIds = todayServices,
                minDepartureSeconds = minTodaySec,
                maxDepartureSeconds = 86_400 * 2,
                limit = BOARD_QUERY_LIMIT
            )
            rows.forEach { candidates.add(today to it) }
        }

        // 3. Tomorrow's early morning departures if today's remaining board has few trips
        if (candidates.size < BOARD_QUERY_LIMIT) {
            val tomorrowServices = getActiveServices(tomorrow)
            if (tomorrowServices.isNotEmpty()) {
                val rows = queryDeparturesChunked(
                    stopIds = stopIds,
                    serviceIds = tomorrowServices,
                    minDepartureSeconds = 0,
                    maxDepartureSeconds = 86_400,
                    limit = BOARD_QUERY_LIMIT
                )
                rows.forEach { candidates.add(tomorrow to it) }
            }
        }

        return candidates
            .asSequence()
            .map { (serviceDate, row) ->
                val scheduledZdt = GtfsTimeParser.toZonedDateTime(
                    serviceDate = serviceDate,
                    secondsSinceMidnight = row.departureSeconds,
                    zoneId = zoneId
                )
                Triple(serviceDate, row, scheduledZdt)
            }
            .filter { (_, _, scheduledZdt) -> !scheduledZdt.isBefore(minDisplayTime) }
            .sortedBy { (_, _, scheduledZdt) -> scheduledZdt }
            .distinctBy { (serviceDate, row, _) ->
                "${GtfsTimeParser.formatGtfsDate(serviceDate)}:${row.tripId}:${row.stopSequence}"
            }
            .take(BOARD_DISPLAY_LIMIT)
            .map { (serviceDate, row, _) ->
                mapRowToDeparture(
                    station = station,
                    serviceDate = serviceDate,
                    row = row,
                    stops = emptyList(),
                    upcomingTrips = emptyList()
                )
            }
            .toList()
    }

    private suspend fun loadNextFiveTrips(
        station: StationConfig,
        stationStopIds: List<String>,
        baseRow: RawGtfsDepartureRow,
        baseServiceDate: LocalDate
    ): UpcomingTripsResult {
        val zoneId = canaryClock.zoneId
        val baseScheduledZdt = GtfsTimeParser.toZonedDateTime(
            serviceDate = baseServiceDate,
            secondsSinceMidnight = baseRow.departureSeconds,
            zoneId = zoneId
        )

        val upcomingCandidates = ArrayList<UpcomingCandidate>()
        var remainingTodayCount = 0

        for (dayOffset in 0L..2L) {
            val date = baseServiceDate.plusDays(dayOffset)
            val serviceIds = getActiveServices(date)
            if (serviceIds.isEmpty()) continue

            val minSec = if (dayOffset == 0L) baseRow.departureSeconds + 1 else 0
            val rows = queryRouteDirectionChunked(
                stopIds = stationStopIds,
                routeId = baseRow.routeId,
                directionId = baseRow.directionId,
                tripHeadsign = baseRow.tripHeadsign,
                serviceIds = serviceIds,
                minDepartureSeconds = minSec,
                limit = 20
            )
            for (candidate in rows) {
                if (baseRow.directionId == null &&
                    baseRow.tripHeadsign.isNullOrBlank() &&
                    !baseRow.lastStopName.isNullOrBlank() &&
                    !candidate.lastStopName.isNullOrBlank() &&
                    !candidate.lastStopName.equals(baseRow.lastStopName, ignoreCase = true)
                ) {
                    continue
                }

                val zdt = GtfsTimeParser.toZonedDateTime(date, candidate.departureSeconds, zoneId)
                if (zdt.isAfter(baseScheduledZdt)) {
                    if (dayOffset == 0L) {
                        remainingTodayCount++
                    }
                    val dayNote = when {
                        dayOffset == 1L -> "Zítra"
                        dayOffset >= 2L -> date.format(SHORT_DAY_FORMATTER)
                        else -> null
                    }
                    upcomingCandidates.add(
                        UpcomingCandidate(
                            serviceDate = date,
                            row = candidate,
                            scheduledZdt = zdt,
                            dayNote = dayNote
                        )
                    )
                }
            }
            if (upcomingCandidates.size >= UPCOMING_TRIPS_LIMIT) break
        }

        val trips = upcomingCandidates
            .sortedBy { it.scheduledZdt }
            .distinctBy {
                "${GtfsTimeParser.formatGtfsDate(it.serviceDate)}:${it.row.tripId}:${it.row.stopSequence}"
            }
            .take(UPCOMING_TRIPS_LIMIT)
            .map { item ->
                val stopRows = gtfsDao.getFullTripStops(item.row.tripId)
                val stops = mapFullTripStopRows(
                    serviceDate = item.serviceDate,
                    stopRows = stopRows,
                    boardingStopSequence = item.row.stopSequence,
                    zoneId = zoneId
                )
                val durationMinutes = computeTravelDurationMinutes(
                    serviceDate = item.serviceDate,
                    boardingSeconds = item.row.departureSeconds,
                    stops = stopRows,
                    fallbackLastSeconds = item.row.lastStopDepartureSeconds,
                    zoneId = zoneId
                )
                UpcomingTrip(
                    tripId = encodeDepartureId(item.serviceDate, item.row.tripId, item.row.stopSequence),
                    scheduledDeparture = item.scheduledZdt,
                    delayMinutes = 0,
                    stops = stops,
                    dayNote = item.dayNote,
                    travelDurationMinutes = durationMinutes,
                    platformLabel = resolvePlatformLabel(station, item.row),
                    destination = resolveDestination(item.row)
                )
            }

        return UpcomingTripsResult(
            trips = trips,
            isLastTripOfDay = remainingTodayCount == 0
        )
    }

    suspend fun resolveLiveStopCodes(station: StationConfig): List<String> {
        return withContext(Dispatchers.IO) {
            val baseCodes = LinkedHashSet<String>()
            station.titsaStopIds
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { baseCodes.add(it) }

            if (baseCodes.isEmpty() || station.isCustom) {
                resolveStationStopEntities(station).forEach { stop ->
                    val code = stop.stopCode?.trim()?.takeIf { it.isNotEmpty() } ?: stop.stopId
                    baseCodes.add(code)
                }
            }

            baseCodes.take(MAX_LIVE_SCRAPE_STOP_CODES)
        }
    }

    private suspend fun resolveStationStopIds(station: StationConfig): List<String> {
        return resolveStationStopEntities(station).map { it.stopId }
    }

    private suspend fun resolveStationStopEntities(station: StationConfig): List<GtfsStopEntity> {
        val keys = station.titsaStopIds.filter { it.isNotBlank() }
        val matched = LinkedHashMap<String, GtfsStopEntity>()

        if (keys.isNotEmpty()) {
            gtfsDao.findStopsByIdsOrCodesOrParent(keys).forEach { stop ->
                matched[stop.stopId] = stop
            }
        }

        if (matched.isEmpty() && station.gtfsNameKeywords.isNotEmpty()) {
            for (keyword in station.gtfsNameKeywords) {
                gtfsDao.findStopsByNameKeyword(keyword).forEach { stop ->
                    matched[stop.stopId] = stop
                }
                if (matched.isNotEmpty()) break
            }
        }

        if (matched.isEmpty()) return emptyList()

        val parentIds = LinkedHashSet<String>()
        parentIds.addAll(keys)
        matched.values.forEach { stop ->
            parentIds.add(stop.stopId)
            stop.parentStation?.takeIf { it.isNotBlank() }?.let { parentIds.add(it) }
        }

        parentIds.chunked(SQL_CHUNK_SIZE).forEach { chunk ->
            gtfsDao.findChildStopsByParents(chunk).forEach { child ->
                matched[child.stopId] = child
            }
        }

        // Expand across opposite road-side poles that share the same normalized name within 500 m
        // (TITSA models bidirectional roadside stops as separate stops without parent_station).
        val anchors = matched.values.toList()
        val queriedAnchors = ArrayList<Pair<String, Pair<Double, Double>>>()
        for (anchor in anchors) {
            val lat = anchor.stopLat ?: continue
            val lon = anchor.stopLon ?: continue
            val normalizedAnchorName = StopGroupingHelper.normalizeForSiblingMatch(anchor.stopName)
            val alreadyQueriedNearby = queriedAnchors.any { (prevName, prevCoords) ->
                prevName == normalizedAnchorName &&
                    StopGroupingHelper.distanceMeters(
                        lat1 = prevCoords.first,
                        lon1 = prevCoords.second,
                        lat2 = lat,
                        lon2 = lon
                    ) <= 50.0
            }
            if (alreadyQueriedNearby) continue
            queriedAnchors.add(normalizedAnchorName to (lat to lon))

            val nearbyStops = gtfsDao.findStopsInBoundingBox(
                minLat = lat - StopGroupingHelper.LAT_DELTA_DEGREES,
                maxLat = lat + StopGroupingHelper.LAT_DELTA_DEGREES,
                minLon = lon - StopGroupingHelper.LON_DELTA_DEGREES,
                maxLon = lon + StopGroupingHelper.LON_DELTA_DEGREES
            )
            for (candidate in nearbyStops) {
                if (candidate.stopId !in matched && StopGroupingHelper.isSiblingStop(anchor, candidate)) {
                    matched[candidate.stopId] = candidate
                }
            }
        }

        return matched.values.toList()
    }

    private suspend fun getActiveServices(date: LocalDate): List<String> {
        val dateStr = GtfsTimeParser.formatGtfsDate(date)
        val calendars = gtfsDao.getCalendarsForDate(dateStr)
        val calendarDates = gtfsDao.getCalendarDatesForDate(dateStr)
        return GtfsCalendarEvaluator.activeServiceIds(
            date = date,
            calendars = calendars,
            calendarDates = calendarDates
        ).toList()
    }

    private suspend fun queryDeparturesChunked(
        stopIds: List<String>,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        maxDepartureSeconds: Int,
        limit: Int
    ): List<RawGtfsDepartureRow> {
        val result = ArrayList<RawGtfsDepartureRow>()
        for (stopChunk in stopIds.chunked(SQL_CHUNK_SIZE)) {
            for (serviceChunk in serviceIds.chunked(SQL_CHUNK_SIZE)) {
                result += gtfsDao.getDeparturesForStopsAndServices(
                    stopIds = stopChunk,
                    serviceIds = serviceChunk,
                    minDepartureSeconds = minDepartureSeconds,
                    maxDepartureSeconds = maxDepartureSeconds,
                    limit = limit
                )
            }
        }
        return result.sortedBy { it.departureSeconds }.take(limit)
    }

    private suspend fun queryRouteDirectionChunked(
        stopIds: List<String>,
        routeId: String,
        directionId: Int?,
        tripHeadsign: String?,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        limit: Int
    ): List<RawGtfsDepartureRow> {
        val result = ArrayList<RawGtfsDepartureRow>()
        for (stopChunk in stopIds.chunked(SQL_CHUNK_SIZE)) {
            for (serviceChunk in serviceIds.chunked(SQL_CHUNK_SIZE)) {
                result += gtfsDao.getDeparturesForRouteAndDirection(
                    stopIds = stopChunk,
                    routeId = routeId,
                    directionId = directionId,
                    tripHeadsign = tripHeadsign,
                    serviceIds = serviceChunk,
                    minDepartureSeconds = minDepartureSeconds,
                    limit = limit
                )
            }
        }
        return result.sortedBy { it.departureSeconds }.take(limit)
    }

    private fun mapRowToDeparture(
        station: StationConfig,
        serviceDate: LocalDate,
        row: RawGtfsDepartureRow,
        stops: List<RouteStop>,
        upcomingTrips: List<UpcomingTrip>,
        isLastTripOfDay: Boolean = false
    ): Departure {
        val zoneId = canaryClock.zoneId
        val lineNumber = row.routeShortName.ifBlank { row.routeId }
        val scheduledDeparture = GtfsTimeParser.toZonedDateTime(
            serviceDate = serviceDate,
            secondsSinceMidnight = row.departureSeconds,
            zoneId = zoneId
        )
        val destination = resolveDestination(row)
        val fallbackCode = row.stopCode?.takeIf { it.isNotBlank() } ?: row.stopId
        val (platformValue, platformLabel) = station.resolvePlatformForLine(
            gtfsPlatformCode = row.platformCode,
            lineNumber = lineNumber,
            fallbackStopCode = fallbackCode
        )

        val durationMinutes = computeTravelDurationMinutes(
            serviceDate = serviceDate,
            boardingSeconds = row.departureSeconds,
            stops = emptyList(),
            fallbackLastSeconds = row.lastStopDepartureSeconds,
            zoneId = zoneId
        ).let { fromRow ->
            if (stops.isNotEmpty()) {
                val originStop = stops.firstOrNull { it.role == StopRole.ORIGIN } ?: stops.first()
                val destinationStop = stops.last()
                ChronoUnit.MINUTES.between(originStop.scheduledTime, destinationStop.scheduledTime)
                    .toInt()
                    .coerceAtLeast(0)
            } else {
                fromRow
            }
        }

        val tags = buildList {
            if (destination.contains("express", ignoreCase = true) ||
                row.routeLongName.contains("express", ignoreCase = true)
            ) {
                add(DepartureTag("gtfs_express", "Express", TagCategory.SERVICE_TYPE))
            }
            add(DepartureTag("gtfs_feed", "GTFS", TagCategory.CUSTOM))
        }

        val lineType = if (tags.any { it.category == TagCategory.SERVICE_TYPE }) {
            LineType.EXPRESS
        } else {
            LineType.INTERURBAN
        }

        return Departure(
            id = encodeDepartureId(serviceDate, row.tripId, row.stopSequence),
            stationId = station.id,
            lineNumber = lineNumber,
            lineColorHex = GtfsTimeParser.parseRouteColor(row.routeColor, lineNumber),
            originStationName = row.stopName.ifBlank { station.stationName },
            destination = destination,
            platform = platformValue,
            platformLabel = platformLabel,
            scheduledDeparture = scheduledDeparture,
            delayMinutes = 0,
            travelDurationMinutes = durationMinutes,
            tags = tags,
            operatorNote = null,
            lineType = lineType,
            tariffZone = null,
            isWheelchairAccessible = true,
            isLastTripOfDay = isLastTripOfDay,
            stops = stops,
            upcomingTrips = upcomingTrips
        )
    }

    private fun mapFullTripStopRows(
        serviceDate: LocalDate,
        stopRows: List<RawTripStopRow>,
        boardingStopSequence: Int,
        zoneId: ZoneId
    ): List<RouteStop> {
        val lastSequence = stopRows.lastOrNull()?.stopSequence
        return stopRows.map { stop ->
            val passSeconds = if (stop.stopSequence == lastSequence) {
                stop.arrivalSeconds
            } else {
                stop.departureSeconds
            }
            val time = GtfsTimeParser.toZonedDateTime(
                serviceDate = serviceDate,
                secondsSinceMidnight = passSeconds,
                zoneId = zoneId
            )
            val role = when {
                stop.stopSequence < boardingStopSequence -> StopRole.PRECEDING
                stop.stopSequence == boardingStopSequence -> StopRole.ORIGIN
                stop.stopSequence == lastSequence -> StopRole.DESTINATION
                else -> StopRole.INTERMEDIATE
            }
            RouteStop(
                stopId = stop.stopId,
                titsaStopCode = stop.stopCode?.takeIf { it.isNotBlank() } ?: stop.stopId,
                name = stop.stopName.ifBlank { stop.stopCode ?: stop.stopId },
                scheduledTime = time,
                estimatedTime = time,
                role = role,
                platform = stop.platformCode?.takeIf { it.isNotBlank() }?.let { "Dársena $it" }
            )
        }
    }

    private fun computeTravelDurationMinutes(
        serviceDate: LocalDate,
        boardingSeconds: Int,
        stops: List<RawTripStopRow>,
        fallbackLastSeconds: Int?,
        zoneId: ZoneId
    ): Int {
        val endSeconds = stops.lastOrNull()?.arrivalSeconds ?: fallbackLastSeconds ?: boardingSeconds
        val startZdt = GtfsTimeParser.toZonedDateTime(serviceDate, boardingSeconds, zoneId)
        val endZdt = GtfsTimeParser.toZonedDateTime(serviceDate, endSeconds, zoneId)
        return ChronoUnit.MINUTES.between(startZdt, endZdt).toInt().coerceAtLeast(0)
    }

    private fun resolveDestination(row: RawGtfsDepartureRow): String {
        val headsign = row.tripHeadsign?.trim()?.takeIf { it.isNotBlank() }
        val lastStop = row.lastStopName?.trim()?.takeIf { it.isNotBlank() }
        if (headsign != null && !headsign.endsWith("...") && !headsign.endsWith("…")) {
            return headsign
        }
        return lastStop ?: headsign ?: row.routeLongName
    }

    private fun resolvePlatformLabel(station: StationConfig, row: RawGtfsDepartureRow): String {
        val lineNumber = row.routeShortName.ifBlank { row.routeId }
        val fallbackCode = row.stopCode?.takeIf { it.isNotBlank() } ?: row.stopId
        return station.resolvePlatformForLine(
            gtfsPlatformCode = row.platformCode,
            lineNumber = lineNumber,
            fallbackStopCode = fallbackCode
        ).second
    }

    private fun encodeDepartureId(serviceDate: LocalDate, tripId: String, stopSequence: Int): String {
        return "gtfs:${GtfsTimeParser.formatGtfsDate(serviceDate)}:$stopSequence:$tripId"
    }

    private fun parseDepartureId(id: String): ParsedDepartureId? {
        val parts = id.split(':', limit = 4)
        if (parts.size != 4 || parts[0] != "gtfs") return null
        val serviceDate = runCatching {
            LocalDate.parse(parts[1], GtfsTimeParser.GTFS_DATE_FORMATTER)
        }.getOrNull() ?: return null
        val stopSequence = parts[2].toIntOrNull() ?: return null
        val tripId = parts[3]
        if (tripId.isEmpty()) return null
        return ParsedDepartureId(serviceDate, stopSequence, tripId)
    }

    private data class ParsedDepartureId(
        val serviceDate: LocalDate,
        val stopSequence: Int,
        val tripId: String
    )

    private data class UpcomingCandidate(
        val serviceDate: LocalDate,
        val row: RawGtfsDepartureRow,
        val scheduledZdt: ZonedDateTime,
        val dayNote: String?
    )

    private data class UpcomingTripsResult(
        val trips: List<UpcomingTrip>,
        val isLastTripOfDay: Boolean
    )

    companion object {
        private val SHORT_DAY_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.")
        private const val SQL_CHUNK_SIZE = 450
        private const val MAX_LIVE_SCRAPE_STOP_CODES = 6
        private const val BOARD_QUERY_LIMIT = 80
        private const val BOARD_DISPLAY_LIMIT = 60
        private const val UPCOMING_TRIPS_LIMIT = 5
    }
}
