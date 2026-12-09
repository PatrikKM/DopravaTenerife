package cz.tenerife.doprava.feature.planner

import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.data.gtfs.GtfsCalendarEvaluator
import cz.tenerife.doprava.data.gtfs.GtfsTimeParser
import cz.tenerife.doprava.data.gtfs.StopGroupingHelper
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import cz.tenerife.doprava.data.local.gtfs.RawCandidateTripStopRow
import cz.tenerife.doprava.data.local.gtfs.RawDirectLegRow
import cz.tenerife.doprava.data.local.gtfs.RawTripStopTimeRow
import cz.tenerife.doprava.data.local.gtfs.RoutePlannerDao
import cz.tenerife.doprava.domain.station.StationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/**
 * Queries Room GTFS timetables and delegates multi-leg pathfinding (0, 1, or 2 transfers)
 * to [GtfsRoutePlannerEngine] without any external/paid API dependencies.
 */
class GtfsRoutePlannerRepository(
    private val routePlannerDao: RoutePlannerDao,
    private val gtfsDao: GtfsDao,
    private val stationRegistry: StationRegistry,
    private val canaryClock: CanaryClock,
    private val engine: GtfsRoutePlannerEngine = GtfsRoutePlannerEngine()
) {

    private val cacheMutex = Mutex()
    private var cachedMetadataTimestamp: Long? = null
    private var cachedStops: List<GtfsStopEntity> = emptyList()
    private var cachedStopsById: Map<String, GtfsStopEntity> = emptyMap()
    private var cachedTransferIndex: GtfsRoutePlannerEngine.TransferIndex? = null

    private suspend fun getStopCatalog(): StopCatalogSnapshot {
        val metaTimestamp = gtfsDao.getMetadata()?.lastUpdatedEpochMillis
        cacheMutex.withLock {
            if (cachedTransferIndex == null || cachedMetadataTimestamp != metaTimestamp) {
                val allStops = gtfsDao.getAllStops()
                val byId = allStops.associateBy { it.stopId }
                cachedStops = allStops
                cachedStopsById = byId
                cachedTransferIndex = engine.buildTransferIndex(byId)
                cachedMetadataTimestamp = metaTimestamp
            }
            return StopCatalogSnapshot(
                hasGtfsData = metaTimestamp != null && cachedStops.isNotEmpty(),
                allStops = cachedStops,
                stopsById = cachedStopsById,
                transferIndex = cachedTransferIndex ?: engine.buildTransferIndex(emptyMap())
            )
        }
    }

    suspend fun resolveStationSelection(stationId: String): PlannerStopSelection? {
        return withContext(Dispatchers.IO) {
            val station = stationRegistry.getStationById(stationId) ?: return@withContext null
            val catalog = getStopCatalog()
            buildStationSelection(station, catalog.allStops)
        }
    }

    suspend fun searchStops(query: String, limit: Int = 25): List<PlannerStopSelection> {
        return withContext(Dispatchers.IO) {
            val catalog = getStopCatalog()
            val trimmed = query.trim()
            val normalizedQuery = StopGroupingHelper.normalizeStopName(trimmed)
            val savedStations = stationRegistry.getStations()

            if (normalizedQuery.isEmpty()) {
                return@withContext savedStations
                    .map { station -> buildStationSelection(station, catalog.allStops) }
                    .filter { it.stopIds.isNotEmpty() || !catalog.hasGtfsData }
                    .take(limit)
            }

            val results = LinkedHashMap<String, PlannerStopSelection>()
            val queryTokens = normalizedQuery.split(' ').filter { it.isNotEmpty() }

            // 1. Registered built-in & custom stations first
            for (station in savedStations) {
                val matchesName = StopGroupingHelper.matchesQueryTokens(
                    stopName = station.stationName,
                    normalizedQuery = normalizedQuery,
                    precomputedTokens = queryTokens
                )
                val matchesCity = StopGroupingHelper.matchesQueryTokens(
                    stopName = station.city,
                    normalizedQuery = normalizedQuery,
                    precomputedTokens = queryTokens
                )
                val matchesCode = station.titsaStopIds.any { id ->
                    id.contains(trimmed, ignoreCase = true)
                }
                if (matchesName || matchesCity || matchesCode) {
                    val selection = buildStationSelection(station, catalog.allStops)
                    if (selection.stopIds.isNotEmpty() || !catalog.hasGtfsData) {
                        results[selection.key] = selection
                    }
                }
            }

            // 2. Grouped GTFS stops from stops.txt (including opposite-direction siblings)
            if (catalog.allStops.isNotEmpty()) {
                val groups = StopGroupingHelper.searchAndGroupStops(
                    allStops = catalog.allStops,
                    query = trimmed,
                    limit = limit
                )
                for (group in groups) {
                    val key = "gtfs_${group.primaryStop.stopId}"
                    val alreadyCovered = results.values.any { existing ->
                        existing.stopIds.isNotEmpty() &&
                            group.allStopIds.all { it in existing.stopIds }
                    }
                    if (!alreadyCovered) {
                        val lang = AppLanguageState.current
                        val subtitle = if (group.isBidirectional) {
                            val codes = group.allStopCodes.joinToString()
                            tr(
                                lang,
                                "Oba směry (${group.stops.size} zast.) · TITSA $codes",
                                "Both directions (${group.stops.size} stops) · TITSA $codes"
                            )
                        } else {
                            val code = group.allStopCodes.firstOrNull() ?: group.primaryStop.stopId
                            val platformSuffix = group.primaryStop.platformCode
                                ?.takeIf { it.isNotBlank() }
                                ?.let { " · Dársena $it" }
                                .orEmpty()
                            "TITSA $code$platformSuffix"
                        }
                        val lat = group.stops.mapNotNull { it.stopLat }.average().takeIf { !it.isNaN() }
                        val lon = group.stops.mapNotNull { it.stopLon }.average().takeIf { !it.isNaN() }
                        results[key] = PlannerStopSelection(
                            key = key,
                            displayName = group.displayName,
                            subtitle = subtitle,
                            stopIds = group.allStopIds,
                            stopCodes = group.allStopCodes,
                            latitude = lat,
                            longitude = lon,
                            stationId = null
                        )
                    }
                    if (results.size >= limit) break
                }
            }

            results.values.take(limit)
        }
    }

    suspend fun planRoute(
        origin: PlannerStopSelection,
        destination: PlannerStopSelection,
        searchDateTime: ZonedDateTime
    ): RoutePlanResult {
        return withContext(Dispatchers.IO) {
            val catalog = getStopCatalog()
            if (!catalog.hasGtfsData) {
                return@withContext RoutePlanResult(
                    itineraries = emptyList(),
                    searchedAt = searchDateTime,
                    hasGtfsData = false
                )
            }

            val originStopIds = expandStopIds(origin.stopIds, catalog)
            val destinationStopIds = expandStopIds(destination.stopIds, catalog)
            if (originStopIds.isEmpty() || destinationStopIds.isEmpty()) {
                return@withContext RoutePlanResult(
                    itineraries = emptyList(),
                    searchedAt = searchDateTime,
                    hasGtfsData = true
                )
            }

            val zoneId = canaryClock.zoneId
            val localSearch = searchDateTime.withZoneSameInstant(zoneId)
            val baseDate = localSearch.toLocalDate()
            val searchSecondsOfDay = localSearch.toLocalTime().toSecondOfDay()
            val minSearchSec = (searchSecondsOfDay - 60).coerceAtLeast(0)
            val maxSearchSecToday = (minSearchSec + TODAY_WINDOW_SECONDS).coerceAtMost(2 * 86_400)

            // Collect day slices (yesterday overnight if early AM, plus today)
            val primarySlices = buildList {
                if (searchSecondsOfDay < 6 * 3600) {
                    val yesterday = baseDate.minusDays(1)
                    val yServices = getActiveServices(yesterday)
                    if (yServices.isNotEmpty()) {
                        add(
                            DaySearchSlice(
                                dayOffset = -1,
                                serviceDate = yesterday,
                                serviceIds = yServices,
                                minBoardSeconds = (86_400 + searchSecondsOfDay - 60).coerceAtLeast(86_400),
                                maxBoardSeconds = 2 * 86_400
                            )
                        )
                    }
                }
                val todayServices = getActiveServices(baseDate)
                if (todayServices.isNotEmpty()) {
                    add(
                        DaySearchSlice(
                            dayOffset = 0,
                            serviceDate = baseDate,
                            serviceIds = todayServices,
                            minBoardSeconds = minSearchSec,
                            maxBoardSeconds = maxSearchSecToday
                        )
                    )
                }
            }

            var candidates = searchDaySlices(
                slices = primarySlices,
                originStopIds = originStopIds,
                destinationStopIds = destinationStopIds,
                catalog = catalog
            )
            var ranked = engine.rankAndSelectCandidates(candidates, maxResults = MAX_ITINERARIES)

            // If fewer than 3 routes remain today (e.g. evening search), also check tomorrow morning
            val shouldSearchTomorrow = ranked.size < 3
            if (shouldSearchTomorrow) {
                val tomorrow = baseDate.plusDays(1)
                val tomorrowServices = getActiveServices(tomorrow)
                if (tomorrowServices.isNotEmpty()) {
                    val tomorrowSlices = listOf(
                        DaySearchSlice(
                            dayOffset = 1,
                            serviceDate = tomorrow,
                            serviceIds = tomorrowServices,
                            minBoardSeconds = 0,
                            maxBoardSeconds = TOMORROW_WINDOW_SECONDS
                        )
                    )
                    val tomorrowCandidates = searchDaySlices(
                        slices = tomorrowSlices,
                        originStopIds = originStopIds,
                        destinationStopIds = destinationStopIds,
                        catalog = catalog
                    )
                    ranked = engine.rankAndSelectCandidates(
                        candidates + tomorrowCandidates,
                        maxResults = MAX_ITINERARIES
                    )
                }
            }

            if (ranked.isEmpty()) {
                return@withContext RoutePlanResult(
                    itineraries = emptyList(),
                    searchedAt = localSearch,
                    hasGtfsData = true
                )
            }

            // Hydrate stops for winning legs only
            val winningTripIds = ranked.flatMap { it.legs }.map { it.tripId }.distinct()
            val stopTimesByTripId = loadStopTimesBatched(winningTripIds)
            val savedStations = stationRegistry.getStations()

            val earliestArrivalSec = ranked.minOf { it.arrivalSeconds }
            val itineraries = ranked.mapIndexed { index, candidate ->
                val legs = candidate.legs.map { leg ->
                    hydrateLeg(
                        leg = leg,
                        stopTimes = stopTimesByTripId[leg.tripId].orEmpty(),
                        stopsById = catalog.stopsById,
                        savedStations = savedStations,
                        zoneId = zoneId
                    )
                }
                val transfers = candidate.transfers.mapIndexed { idx, spec ->
                    val nextLeg = legs.getOrNull(idx + 1)
                    val arrStop = catalog.stopsById[spec.arrivalStopId]
                    val depStop = catalog.stopsById[spec.departureStopId]
                    PlannedTransfer(
                        arrivalStopId = spec.arrivalStopId,
                        arrivalStopCode = arrStop?.stopCode?.takeIf { it.isNotBlank() } ?: spec.arrivalStopId,
                        arrivalStopName = arrStop?.stopName ?: spec.arrivalStopId,
                        arrivalLat = arrStop?.stopLat,
                        arrivalLon = arrStop?.stopLon,
                        departureStopId = spec.departureStopId,
                        departureStopCode = depStop?.stopCode?.takeIf { it.isNotBlank() } ?: spec.departureStopId,
                        departureStopName = depStop?.stopName ?: spec.departureStopId,
                        departureLat = depStop?.stopLat,
                        departureLon = depStop?.stopLon,
                        departurePlatform = nextLeg?.boardingPlatform,
                        waitMinutes = spec.waitMinutes,
                        walkDistanceMeters = spec.walkDistanceMeters,
                        isMajorHub = spec.isMajorHub
                    )
                }
                val firstDep = legs.first().departureTime
                val lastArr = legs.last().arrivalTime
                val totalDurationMinutes = ChronoUnit.MINUTES.between(firstDep, lastArr).toInt().coerceAtLeast(0)
                val totalWaitMinutes = transfers.sumOf { it.waitMinutes }

                val badges = buildList {
                    if (transfers.isEmpty()) add(ItineraryBadge.DIRECT)
                    if (candidate.arrivalSeconds == earliestArrivalSec) add(ItineraryBadge.FASTEST)
                    if (candidate.isNextDay) add(ItineraryBadge.TOMORROW)
                }

                val legKey = candidate.legs.joinToString("_") { "${it.tripId}:${it.boardingSequence}" }
                PlannedItinerary(
                    id = "itin_${index}_$legKey",
                    legs = legs,
                    transfers = transfers,
                    departureTime = firstDep,
                    arrivalTime = lastArr,
                    totalDurationMinutes = totalDurationMinutes,
                    totalWaitMinutes = totalWaitMinutes,
                    isNextDay = candidate.isNextDay,
                    badges = badges
                )
            }

            RoutePlanResult(
                itineraries = itineraries,
                searchedAt = localSearch,
                hasGtfsData = true
            )
        }
    }

    private suspend fun searchDaySlices(
        slices: List<DaySearchSlice>,
        originStopIds: List<String>,
        destinationStopIds: List<String>,
        catalog: StopCatalogSnapshot
    ): List<GtfsRoutePlannerEngine.ItineraryCandidate> {
        if (slices.isEmpty()) return emptyList()

        // 1. Direct trips across slices
        val timedDirect = ArrayList<GtfsRoutePlannerEngine.TimedDirectRow>()
        for (slice in slices) {
            val rows = queryDirectLegsBatched(
                originStopIds = originStopIds,
                destinationStopIds = destinationStopIds,
                serviceIds = slice.serviceIds,
                minDepartureSeconds = slice.minBoardSeconds,
                maxDepartureSeconds = slice.maxBoardSeconds
            )
            rows.forEach { row ->
                timedDirect.add(
                    GtfsRoutePlannerEngine.TimedDirectRow(
                        dayOffset = slice.dayOffset,
                        serviceDate = slice.serviceDate,
                        row = row
                    )
                )
            }
        }
        val directCandidates = engine.planDirectCandidates(timedDirect)

        // 2. Collect Leg 1 departing from origin and Leg 2 arriving at destination
        val timedLeg1 = ArrayList<GtfsRoutePlannerEngine.TimedCandidateTrip>()
        val timedLeg2 = ArrayList<GtfsRoutePlannerEngine.TimedCandidateTrip>()

        for (slice in slices) {
            val leg1Rows = queryDepartingCandidatesBatched(
                stopIds = originStopIds,
                serviceIds = slice.serviceIds,
                minDepartureSeconds = slice.minBoardSeconds,
                maxDepartureSeconds = slice.maxBoardSeconds,
                limit = LEG_CANDIDATE_LIMIT
            )
            leg1Rows.forEach { row ->
                timedLeg1.add(
                    GtfsRoutePlannerEngine.TimedCandidateTrip(
                        dayOffset = slice.dayOffset,
                        serviceDate = slice.serviceDate,
                        row = row
                    )
                )
            }

            val leg2MaxSec = (slice.maxBoardSeconds + ARRIVAL_EXTENSION_SECONDS).coerceAtMost(2 * 86_400)
            val leg2Rows = queryArrivingCandidatesBatched(
                stopIds = destinationStopIds,
                serviceIds = slice.serviceIds,
                minDepartureSeconds = slice.minBoardSeconds,
                maxDepartureSeconds = leg2MaxSec,
                limit = LEG_CANDIDATE_LIMIT
            )
            leg2Rows.forEach { row ->
                timedLeg2.add(
                    GtfsRoutePlannerEngine.TimedCandidateTrip(
                        dayOffset = slice.dayOffset,
                        serviceDate = slice.serviceDate,
                        row = row
                    )
                )
            }
        }

        val allLegTripIds = (timedLeg1.map { it.row.tripId } + timedLeg2.map { it.row.tripId }).distinct()
        val stopTimesByTripId = loadStopTimesBatched(allLegTripIds)

        val oneTransferCandidates = engine.planOneTransferCandidates(
            leg1Trips = timedLeg1,
            leg1StopTimesByTripId = stopTimesByTripId,
            leg2Trips = timedLeg2,
            leg2StopTimesByTripId = stopTimesByTripId,
            transferIndex = catalog.transferIndex
        )

        val combined = ArrayList<GtfsRoutePlannerEngine.ItineraryCandidate>(
            directCandidates.size + oneTransferCandidates.size
        )
        combined.addAll(directCandidates)
        combined.addAll(oneTransferCandidates)

        // 3. Hub-bridged 2-transfer fallback when direct + 1-transfer produce < 2 options
        val preliminary = engine.rankAndSelectCandidates(combined, maxResults = MAX_ITINERARIES)
        if (preliminary.size < 2 && timedLeg1.isNotEmpty() && timedLeg2.isNotEmpty()) {
            val hub1Ids = LinkedHashSet<String>()
            for (leg1 in timedLeg1) {
                val sts = stopTimesByTripId[leg1.row.tripId] ?: continue
                for (st in sts) {
                    if (st.stopSequence > leg1.row.stopSequence &&
                        catalog.transferIndex.isMajorHub(st.stopId)
                    ) {
                        catalog.transferIndex.nearbyTransferLinks(st.stopId).forEach { link ->
                            hub1Ids.add(link.targetStopId)
                        }
                    }
                }
            }

            val hub2Ids = LinkedHashSet<String>()
            for (leg2 in timedLeg2) {
                val sts = stopTimesByTripId[leg2.row.tripId] ?: continue
                for (st in sts) {
                    if (st.stopSequence < leg2.row.stopSequence &&
                        catalog.transferIndex.isMajorHub(st.stopId)
                    ) {
                        catalog.transferIndex.nearbyTransferLinks(st.stopId).forEach { link ->
                            hub2Ids.add(link.targetStopId)
                        }
                    }
                }
            }

            if (hub1Ids.isNotEmpty() && hub2Ids.isNotEmpty()) {
                val bridgeRows = ArrayList<GtfsRoutePlannerEngine.TimedDirectRow>()
                val h1List = hub1Ids.toList()
                val h2List = hub2Ids.toList()
                for (slice in slices) {
                    val found = queryDirectLegsBatched(
                        originStopIds = h1List,
                        destinationStopIds = h2List,
                        serviceIds = slice.serviceIds,
                        minDepartureSeconds = slice.minBoardSeconds,
                        maxDepartureSeconds = (slice.maxBoardSeconds + ARRIVAL_EXTENSION_SECONDS)
                            .coerceAtMost(2 * 86_400),
                        limit = BRIDGE_QUERY_LIMIT
                    )
                    found.forEach { row ->
                        bridgeRows.add(
                            GtfsRoutePlannerEngine.TimedDirectRow(
                                dayOffset = slice.dayOffset,
                                serviceDate = slice.serviceDate,
                                row = row
                            )
                        )
                    }
                }
                if (bridgeRows.isNotEmpty()) {
                    val twoTransfer = engine.planTwoTransferCandidates(
                        leg1Trips = timedLeg1,
                        leg1StopTimesByTripId = stopTimesByTripId,
                        bridgeLegs = bridgeRows,
                        leg3Trips = timedLeg2,
                        leg3StopTimesByTripId = stopTimesByTripId,
                        transferIndex = catalog.transferIndex
                    )
                    combined.addAll(twoTransfer)
                }
            }
        }

        return combined
    }

    private fun hydrateLeg(
        leg: GtfsRoutePlannerEngine.ItineraryLegCandidate,
        stopTimes: List<RawTripStopTimeRow>,
        stopsById: Map<String, GtfsStopEntity>,
        savedStations: List<StationConfig>,
        zoneId: java.time.ZoneId
    ): PlannedRouteLeg {
        val boardStop = stopsById[leg.boardingStopId]
        val alightStop = stopsById[leg.alightingStopId]
        val relativeBoardSec = (leg.absDepartureSeconds - leg.dayOffset * GtfsRoutePlannerEngine.SECONDS_PER_DAY)
            .toInt()
            .coerceAtLeast(0)
        val relativeAlightSec = (leg.absArrivalSeconds - leg.dayOffset * GtfsRoutePlannerEngine.SECONDS_PER_DAY)
            .toInt()
            .coerceAtLeast(0)

        val departureTime = GtfsTimeParser.toZonedDateTime(leg.serviceDate, relativeBoardSec, zoneId)
        val arrivalTime = GtfsTimeParser.toZonedDateTime(leg.serviceDate, relativeAlightSec, zoneId)
        val durationMinutes = ChronoUnit.MINUTES.between(departureTime, arrivalTime).toInt().coerceAtLeast(0)

        val segmentStops = stopTimes
            .filter { it.stopSequence in leg.boardingSequence..leg.alightingSequence }
            .map { st ->
                val entity = stopsById[st.stopId]
                val stopName = entity?.stopName?.takeIf { it.isNotBlank() } ?: st.stopId
                val sec = if (st.stopSequence == leg.boardingSequence) st.departureSeconds else st.arrivalSeconds
                PlannedLegStop(
                    stopId = st.stopId,
                    stopCode = entity?.stopCode?.takeIf { it.isNotBlank() } ?: st.stopId,
                    name = stopName,
                    time = GtfsTimeParser.toZonedDateTime(leg.serviceDate, sec, zoneId),
                    latitude = entity?.stopLat,
                    longitude = entity?.stopLon,
                    isTransferHub = GtfsRoutePlannerEngine.isMajorTransferHub(stopName)
                )
            }

        val boardStopCode = boardStop?.stopCode?.takeIf { it.isNotBlank() } ?: leg.boardingStopId
        val boardStopName = boardStop?.stopName?.takeIf { it.isNotBlank() } ?: boardStopCode
        val alightStopCode = alightStop?.stopCode?.takeIf { it.isNotBlank() } ?: leg.alightingStopId
        val alightStopName = alightStop?.stopName?.takeIf { it.isNotBlank() } ?: alightStopCode

        val matchingStation = savedStations.firstOrNull { station ->
            leg.boardingStopId in station.titsaStopIds ||
                boardStopCode in station.titsaStopIds ||
                (boardStop?.parentStation != null && boardStop.parentStation in station.titsaStopIds)
        }
        val platformLabel = if (matchingStation != null) {
            matchingStation.resolvePlatformForLine(
                gtfsPlatformCode = boardStop?.platformCode,
                lineNumber = leg.routeShortName.ifBlank { leg.routeId },
                fallbackStopCode = boardStopCode
            ).second
        } else {
            val code = boardStop?.platformCode?.trim()?.takeIf { it.isNotEmpty() }
            if (code != null) "Dársena $code" else "Zast. $boardStopCode"
        }

        val resolvedHeadsign = leg.tripHeadsign?.trim()?.takeIf {
            it.isNotEmpty() && !it.endsWith("...") && !it.endsWith("…")
        } ?: alightStopName

        return PlannedRouteLeg(
            tripId = leg.tripId,
            serviceDate = leg.serviceDate,
            routeId = leg.routeId,
            lineNumber = leg.routeShortName.ifBlank { leg.routeId },
            routeLongName = leg.routeLongName,
            routeColorHex = GtfsTimeParser.parseRouteColor(leg.routeColor, leg.routeShortName),
            headsign = resolvedHeadsign,
            boardingStopId = leg.boardingStopId,
            boardingStopCode = boardStopCode,
            boardingStopName = boardStopName,
            boardingSequence = leg.boardingSequence,
            boardingPlatform = platformLabel,
            departureTime = departureTime,
            alightingStopId = leg.alightingStopId,
            alightingStopCode = alightStopCode,
            alightingStopName = alightStopName,
            alightingSequence = leg.alightingSequence,
            arrivalTime = arrivalTime,
            durationMinutes = durationMinutes,
            intermediateStopCount = (segmentStops.size - 2).coerceAtLeast(0),
            stops = segmentStops
        )
    }

    private fun buildStationSelection(
        station: StationConfig,
        allStops: List<GtfsStopEntity>
    ): PlannerStopSelection {
        val matched = LinkedHashMap<String, GtfsStopEntity>()
        val keys = station.titsaStopIds.filter { it.isNotBlank() }
        if (keys.isNotEmpty()) {
            for (stop in allStops) {
                if (stop.stopId in keys || stop.stopCode in keys || stop.parentStation in keys) {
                    matched[stop.stopId] = stop
                }
            }
        }
        if (matched.isEmpty() && station.gtfsNameKeywords.isNotEmpty()) {
            for (keyword in station.gtfsNameKeywords) {
                val upperKeyword = keyword.uppercase()
                for (stop in allStops) {
                    if (stop.stopName.uppercase().contains(upperKeyword)) {
                        matched[stop.stopId] = stop
                    }
                }
                if (matched.isNotEmpty()) break
            }
        }
        if (matched.isNotEmpty()) {
            val parents = matched.values.map { it.stopId }.toSet()
            for (stop in allStops) {
                if (stop.parentStation in parents) {
                    matched[stop.stopId] = stop
                }
            }
            if (!station.isCustom && matched.size == 1) {
                val anchor = matched.values.first()
                for (candidate in allStops) {
                    if (candidate.stopId !in matched &&
                        StopGroupingHelper.isSiblingStop(anchor, candidate)
                    ) {
                        matched[candidate.stopId] = candidate
                    }
                }
            }
        }

        val stopIds = matched.keys.toList().ifEmpty { station.titsaStopIds }
        val stopCodes = matched.values
            .map { it.stopCode?.takeIf { c -> c.isNotBlank() } ?: it.stopId }
            .distinct()
            .ifEmpty { station.titsaStopIds }
        val lat = matched.values.mapNotNull { it.stopLat }.average().takeIf { !it.isNaN() }
        val lon = matched.values.mapNotNull { it.stopLon }.average().takeIf { !it.isNaN() }

        val subtitle = station.subtitle ?: if (stopCodes.isNotEmpty()) {
            "${station.city} · TITSA ${stopCodes.joinToString()}"
        } else {
            station.city
        }

        return PlannerStopSelection(
            key = "station_${station.id}",
            displayName = station.stationName,
            subtitle = subtitle,
            stopIds = stopIds,
            stopCodes = stopCodes,
            latitude = lat,
            longitude = lon,
            stationId = station.id
        )
    }

    private fun expandStopIds(stopIds: List<String>, catalog: StopCatalogSnapshot): List<String> {
        val result = LinkedHashSet<String>(stopIds)
        for (id in stopIds) {
            for (stop in catalog.allStops) {
                if (stop.parentStation == id || stop.stopCode == id) {
                    result.add(stop.stopId)
                }
            }
        }
        return result.toList()
    }

    private suspend fun getActiveServices(date: LocalDate): List<String> {
        val dateStr = GtfsTimeParser.formatGtfsDate(date)
        val calendars = gtfsDao.getCalendarsForDate(dateStr)
        val exceptions = gtfsDao.getCalendarDatesForDate(dateStr)
        return GtfsCalendarEvaluator.activeServiceIds(date, calendars, exceptions).toList()
    }

    private suspend fun queryDirectLegsBatched(
        originStopIds: List<String>,
        destinationStopIds: List<String>,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        maxDepartureSeconds: Int,
        limit: Int = DIRECT_QUERY_LIMIT
    ): List<RawDirectLegRow> {
        if (originStopIds.isEmpty() || destinationStopIds.isEmpty() || serviceIds.isEmpty()) {
            return emptyList()
        }
        val originChunk = originStopIds.take(MAX_ENDPOINT_STOP_IDS)
        val destChunk = destinationStopIds.take(MAX_ENDPOINT_STOP_IDS)
        val serviceBudget = (SQL_BIND_LIMIT - originChunk.size - destChunk.size - 10).coerceAtLeast(50)
        val collected = ArrayList<RawDirectLegRow>()
        for (svcChunk in serviceIds.chunked(serviceBudget)) {
            collected.addAll(
                routePlannerDao.findDirectTripLegs(
                    originStopIds = originChunk,
                    destinationStopIds = destChunk,
                    serviceIds = svcChunk,
                    minDepartureSeconds = minDepartureSeconds,
                    maxDepartureSeconds = maxDepartureSeconds,
                    limit = limit
                )
            )
        }
        return collected
    }

    private suspend fun queryDepartingCandidatesBatched(
        stopIds: List<String>,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        maxDepartureSeconds: Int,
        limit: Int
    ): List<RawCandidateTripStopRow> {
        if (stopIds.isEmpty() || serviceIds.isEmpty()) return emptyList()
        val stops = stopIds.take(MAX_ENDPOINT_STOP_IDS)
        val serviceBudget = (SQL_BIND_LIMIT - stops.size - 10).coerceAtLeast(50)
        val collected = ArrayList<RawCandidateTripStopRow>()
        for (svcChunk in serviceIds.chunked(serviceBudget)) {
            collected.addAll(
                routePlannerDao.getDepartingTripCandidates(
                    stopIds = stops,
                    serviceIds = svcChunk,
                    minDepartureSeconds = minDepartureSeconds,
                    maxDepartureSeconds = maxDepartureSeconds,
                    limit = limit
                )
            )
        }
        return collected
    }

    private suspend fun queryArrivingCandidatesBatched(
        stopIds: List<String>,
        serviceIds: List<String>,
        minDepartureSeconds: Int,
        maxDepartureSeconds: Int,
        limit: Int
    ): List<RawCandidateTripStopRow> {
        if (stopIds.isEmpty() || serviceIds.isEmpty()) return emptyList()
        val stops = stopIds.take(MAX_ENDPOINT_STOP_IDS)
        val serviceBudget = (SQL_BIND_LIMIT - stops.size - 10).coerceAtLeast(50)
        val collected = ArrayList<RawCandidateTripStopRow>()
        for (svcChunk in serviceIds.chunked(serviceBudget)) {
            collected.addAll(
                routePlannerDao.getArrivingTripCandidates(
                    stopIds = stops,
                    serviceIds = svcChunk,
                    minDepartureSeconds = minDepartureSeconds,
                    maxDepartureSeconds = maxDepartureSeconds,
                    limit = limit
                )
            )
        }
        return collected
    }

    private suspend fun loadStopTimesBatched(
        tripIds: List<String>
    ): Map<String, List<RawTripStopTimeRow>> {
        if (tripIds.isEmpty()) return emptyMap()
        val result = HashMap<String, MutableList<RawTripStopTimeRow>>(tripIds.size)
        for (chunk in tripIds.chunked(SQL_BIND_LIMIT)) {
            val rows = routePlannerDao.getStopTimesForTrips(chunk)
            for (row in rows) {
                result.getOrPut(row.tripId) { ArrayList() }.add(row)
            }
        }
        return result
    }

    private data class StopCatalogSnapshot(
        val hasGtfsData: Boolean,
        val allStops: List<GtfsStopEntity>,
        val stopsById: Map<String, GtfsStopEntity>,
        val transferIndex: GtfsRoutePlannerEngine.TransferIndex
    )

    private data class DaySearchSlice(
        val dayOffset: Int,
        val serviceDate: LocalDate,
        val serviceIds: List<String>,
        val minBoardSeconds: Int,
        val maxBoardSeconds: Int
    )

    companion object {
        private const val SQL_BIND_LIMIT = 450
        private const val MAX_ENDPOINT_STOP_IDS = 120
        private const val DIRECT_QUERY_LIMIT = 40
        private const val LEG_CANDIDATE_LIMIT = 180
        private const val BRIDGE_QUERY_LIMIT = 90
        private const val TODAY_WINDOW_SECONDS = 12 * 3600
        private const val ARRIVAL_EXTENSION_SECONDS = 4 * 3600
        private const val TOMORROW_WINDOW_SECONDS = 15 * 3600
        private const val MAX_ITINERARIES = 6
    }
}
