package cz.tenerife.doprava.feature.nearby

import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.data.gtfs.GtfsTimeParser
import cz.tenerife.doprava.data.gtfs.StopGroupingHelper
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import cz.tenerife.doprava.data.local.gtfs.RawStopDepartingRouteRow
import cz.tenerife.doprava.data.local.gtfs.RawTripStopRow
import cz.tenerife.doprava.data.location.GeoPoint
import cz.tenerife.doprava.data.location.TenerifeGeoHelper
import cz.tenerife.doprava.feature.lines.RouteDiagramStop
import cz.tenerife.doprava.feature.lines.TitsaBusLineFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random

data class NearbyLookupResult(
    val areaLabel: String,
    val stops: List<NearbyStopItem>,
    val isOfflineFallback: Boolean
)

/**
 * Pure Kotlin helper for clustering departing bus poles into logical bidirectional stops
 * and summarizing long GTFS stop sequences into concise schematic chains.
 */
object NearbyStopClusterer {

    fun selectNearestDepartingStops(
        origin: GeoPoint,
        allTenerifeStops: List<GtfsStopEntity>,
        routesByStopId: Map<String, List<RawStopDepartingRouteRow>>,
        limit: Int = 3
    ): List<NearbyStopItem> {
        val departingEntries = allTenerifeStops.mapNotNull { stop ->
            val lat = stop.stopLat ?: return@mapNotNull null
            val lon = stop.stopLon ?: return@mapNotNull null
            val validRoutes = (routesByStopId[stop.stopId] ?: emptyList())
                .filter { row ->
                    TitsaBusLineFilter.isBusRoute(
                        routeType = row.routeType,
                        shortName = row.routeShortName,
                        longName = row.routeLongName
                    )
                }
            if (validRoutes.isEmpty()) return@mapNotNull null
            val dist = StopGroupingHelper.distanceMeters(origin.latitude, origin.longitude, lat, lon)
            Triple(stop, dist, validRoutes)
        }.sortedBy { it.second }

        if (departingEntries.isEmpty()) return emptyList()

        val visited = HashSet<String>()
        val selectedItems = ArrayList<NearbyStopItem>()

        for ((seedStop, _, _) in departingEntries) {
            if (!visited.add(seedStop.stopId)) continue

            val clusterStops = ArrayList<GtfsStopEntity>()
            clusterStops.add(seedStop)
            val clusterRoutes = ArrayList<RawStopDepartingRouteRow>()
            clusterRoutes.addAll(routesByStopId[seedStop.stopId].orEmpty())

            // Merge sibling poles within 500 m (opposite-direction poles / interchange bays).
            for ((candidateStop, _, candidateRoutes) in departingEntries) {
                if (candidateStop.stopId in visited) continue
                if (StopGroupingHelper.isSiblingStop(seedStop, candidateStop)) {
                    visited.add(candidateStop.stopId)
                    clusterStops.add(candidateStop)
                    clusterRoutes.addAll(candidateRoutes)
                }
            }

            // Pick closest physical pole in cluster so distance and Google Maps walking target match reality.
            val closestEntry = clusterStops.minBy { stop ->
                StopGroupingHelper.distanceMeters(
                    origin.latitude,
                    origin.longitude,
                    stop.stopLat ?: origin.latitude,
                    stop.stopLon ?: origin.longitude
                )
            }
            val closestDist = StopGroupingHelper.distanceMeters(
                origin.latitude,
                origin.longitude,
                closestEntry.stopLat ?: origin.latitude,
                closestEntry.stopLon ?: origin.longitude
            )
            val displayName = pickBestDisplayName(clusterStops)
            val lineBadges = buildLineBadges(clusterRoutes)

            selectedItems.add(
                NearbyStopItem(
                    rank = selectedItems.size + 1,
                    primaryStopId = closestEntry.stopId,
                    stopCode = closestEntry.stopCode?.trim()?.takeIf { it.isNotEmpty() } ?: closestEntry.stopId,
                    allStopIds = clusterStops.map { it.stopId }.distinct(),
                    allStopCodes = clusterStops.map { stop ->
                        stop.stopCode?.trim()?.takeIf { it.isNotEmpty() } ?: stop.stopId
                    }.distinct(),
                    name = displayName,
                    latitude = closestEntry.stopLat ?: origin.latitude,
                    longitude = closestEntry.stopLon ?: origin.longitude,
                    distanceMeters = closestDist,
                    walkingMinutes = TenerifeGeoHelper.estimateWalkingMinutes(closestDist),
                    isTransferHub = TitsaBusLineFilter.isTransferStopName(displayName),
                    isBidirectional = clusterStops.size > 1,
                    lineBadges = lineBadges
                )
            )

            if (selectedItems.size >= limit) break
        }

        return selectedItems
    }

    fun buildKeyStops(
        stops: List<RouteDiagramStop>,
        maxStops: Int = 7
    ): List<RouteDiagramStop> {
        if (stops.size <= maxStops) return stops
        if (stops.size <= 2) return stops

        val resultIndices = linkedSetOf(0)
        val transferIndices = stops.indices.filter { idx ->
            idx > 0 && idx < stops.lastIndex && stops[idx].isTransferHub
        }

        val middleBudget = (maxStops - 2).coerceAtLeast(1)
        if (transferIndices.size <= middleBudget) {
            resultIndices.addAll(transferIndices)
            val remaining = middleBudget - transferIndices.size
            if (remaining > 0) {
                val mid = stops.lastIndex / 2
                if (mid in 1 until stops.lastIndex) {
                    resultIndices.add(mid)
                }
            }
        } else {
            // Evenly sample transfer hubs to fit budget.
            for (slot in 0 until middleBudget) {
                val pick = (slot * transferIndices.size) / middleBudget
                resultIndices.add(transferIndices[pick])
            }
        }

        resultIndices.add(stops.lastIndex)
        return resultIndices.sorted().map { stops[it] }
    }

    private fun pickBestDisplayName(stops: List<GtfsStopEntity>): String {
        return stops
            .map { it.stopName.trim() }
            .filter { it.isNotEmpty() }
            .maxWithOrNull(compareBy({ it.length }))
            ?: stops.first().stopName
    }

    private fun buildLineBadges(routes: List<RawStopDepartingRouteRow>): List<LineBadgeInfo> {
        return routes
            .filter { TitsaBusLineFilter.isBusRoute(it.routeType, it.routeShortName, it.routeLongName) }
            .map { row ->
                val short = row.routeShortName.ifBlank { row.routeId }.trim()
                LineBadgeInfo(
                    shortName = short,
                    colorHex = GtfsTimeParser.parseRouteColor(row.routeColor, short)
                )
            }
            .distinctBy { TitsaBusLineFilter.normalizeLineKey(it.shortName) }
            .sortedWith(
                compareBy<LineBadgeInfo>(
                    { TitsaBusLineFilter.naturalRouteSortKey(it.shortName).first },
                    { TitsaBusLineFilter.naturalRouteSortKey(it.shortName).second }
                )
            )
    }
}

class NearbyStopsRepository(
    private val gtfsDao: GtfsDao
) {

    suspend fun findNearestStops(
        origin: GeoPoint,
        limit: Int = 3
    ): NearbyLookupResult = withContext(Dispatchers.IO) {
        val allTenerifeStops = gtfsDao.getStopsWithCoordinates().filter { stop ->
            val lat = stop.stopLat ?: return@filter false
            val lon = stop.stopLon ?: return@filter false
            TenerifeGeoHelper.isOnTenerife(GeoPoint(lat, lon))
        }

        if (allTenerifeStops.isEmpty()) {
            return@withContext NearbyDemoFallback.findNearestStops(origin, limit)
        }

        val sortedByDistance = allTenerifeStops.sortedBy { stop ->
            StopGroupingHelper.distanceMeters(
                origin.latitude,
                origin.longitude,
                stop.stopLat!!,
                stop.stopLon!!
            )
        }

        val departingStopsPool = ArrayList<GtfsStopEntity>()
        val routesByStopId = HashMap<String, List<RawStopDepartingRouteRow>>()
        val candidateClusters = HashSet<String>()

        var offset = 0
        while (offset < sortedByDistance.size && offset < MAX_PHYSICAL_STOPS_SCAN) {
            val batch = sortedByDistance.subList(
                offset,
                minOf(offset + SCAN_BATCH_SIZE, sortedByDistance.size)
            )
            offset += SCAN_BATCH_SIZE

            val batchRows = gtfsDao.getDepartingBusRoutesForStops(batch.map { it.stopId })
                .filter { TitsaBusLineFilter.isBusRoute(it.routeType, it.routeShortName, it.routeLongName) }

            if (batchRows.isEmpty()) continue

            val groupedBatch = batchRows.groupBy { it.stopId }
            for (stop in batch) {
                val stopRoutes = groupedBatch[stop.stopId].orEmpty()
                if (stopRoutes.isNotEmpty()) {
                    departingStopsPool.add(stop)
                    routesByStopId[stop.stopId] = stopRoutes
                }
            }

            // Estimate whether we already found enough distinct logical stop clusters + margin for siblings.
            val currentClusters = NearbyStopClusterer.selectNearestDepartingStops(
                origin = origin,
                allTenerifeStops = departingStopsPool,
                routesByStopId = routesByStopId,
                limit = limit + 2
            )
            candidateClusters.clear()
            candidateClusters.addAll(currentClusters.map { it.primaryStopId })

            if (currentClusters.size >= limit &&
                offset >= sortedByDistance.size.coerceAtMost(SCAN_BATCH_SIZE)
            ) {
                val thirdDistance = currentClusters.getOrNull(limit - 1)?.distanceMeters ?: Double.MAX_VALUE
                val lastScannedStop = batch.lastOrNull()
                val lastScannedDist = if (lastScannedStop != null) {
                    StopGroupingHelper.distanceMeters(
                        origin.latitude,
                        origin.longitude,
                        lastScannedStop.stopLat!!,
                        lastScannedStop.stopLon!!
                    )
                } else {
                    0.0
                }
                if (lastScannedDist > thirdDistance + StopGroupingHelper.MAX_SIBLING_DISTANCE_METERS) {
                    break
                }
            }
        }

        if (departingStopsPool.isEmpty()) {
            return@withContext NearbyDemoFallback.findNearestStops(origin, limit)
        }

        // Ensure all opposite-direction sibling poles within 500 m of the winners are also inspected
        // even if one pole sits slightly farther away than the nearest cluster cutoff.
        val missingSiblingIds = ArrayList<GtfsStopEntity>()
        for (winner in departingStopsPool) {
            for (candidate in allTenerifeStops) {
                if (candidate.stopId !in routesByStopId && StopGroupingHelper.isSiblingStop(winner, candidate)) {
                    missingSiblingIds.add(candidate)
                }
            }
        }
        if (missingSiblingIds.isNotEmpty()) {
            missingSiblingIds.distinctBy { it.stopId }.chunked(SCAN_BATCH_SIZE).forEach { chunk ->
                val siblingRows = gtfsDao.getDepartingBusRoutesForStops(chunk.map { it.stopId })
                    .filter { TitsaBusLineFilter.isBusRoute(it.routeType, it.routeShortName, it.routeLongName) }
                val grouped = siblingRows.groupBy { it.stopId }
                for (stop in chunk) {
                    val rows = grouped[stop.stopId].orEmpty()
                    if (rows.isNotEmpty()) {
                        departingStopsPool.add(stop)
                        routesByStopId[stop.stopId] = rows
                    }
                }
            }
        }

        val items = NearbyStopClusterer.selectNearestDepartingStops(
            origin = origin,
            allTenerifeStops = departingStopsPool.distinctBy { it.stopId },
            routesByStopId = routesByStopId,
            limit = limit
        )

        val areaLabel = items.firstOrNull()?.name ?: "Tenerife"
        NearbyLookupResult(
            areaLabel = areaLabel,
            stops = items,
            isOfflineFallback = false
        )
    }

    suspend fun loadReachableRoutes(
        stop: NearbyStopItem,
        isOfflineFallback: Boolean
    ): List<ReachableRoute> = withContext(Dispatchers.IO) {
        if (isOfflineFallback || stop.allStopIds.isEmpty()) {
            return@withContext NearbyDemoFallback.getRoutesForStop(stop.primaryStopId)
        }

        val rawRows = gtfsDao.getDepartingBusRoutesForStops(stop.allStopIds)
            .filter { TitsaBusLineFilter.isBusRoute(it.routeType, it.routeShortName, it.routeLongName) }

        if (rawRows.isEmpty()) {
            return@withContext NearbyDemoFallback.getRoutesForStop(stop.primaryStopId)
        }

        val deduplicatedSpecs = rawRows
            .distinctBy { row ->
                "${row.routeId}_${row.directionId ?: -1}_${row.tripHeadsign.orEmpty().trim().uppercase(Locale.ROOT)}"
            }
            .sortedWith(
                compareBy<RawStopDepartingRouteRow>(
                    { TitsaBusLineFilter.naturalRouteSortKey(it.routeShortName).first },
                    { TitsaBusLineFilter.naturalRouteSortKey(it.routeShortName).second },
                    { it.directionId ?: Int.MAX_VALUE }
                )
            )
            .take(MAX_ROUTES_TO_EXPAND)

        val results = ArrayList<ReachableRoute>()
        for (spec in deduplicatedSpecs) {
            val stopRows = gtfsDao.getTripStopsFromSequence(
                tripId = spec.tripId,
                fromStopSequence = spec.boardingSequence
            )
            if (stopRows.size < 2) continue

            val diagramStops = mapToDiagramStops(stopRows)
            val destination = spec.tripHeadsign?.trim()?.takeIf { it.isNotEmpty() }
                ?: diagramStops.lastOrNull()?.name
                ?: spec.routeLongName.ifBlank { tr(AppLanguageState.current, "Cílová zastávka", "Destination stop") }

            val firstSec = stopRows.first().departureSeconds
            val lastSec = stopRows.last().arrivalSeconds
            val durationMin = if (lastSec > firstSec) {
                ((lastSec - firstSec) / 60.0).roundToInt().coerceAtLeast(1)
            } else {
                null
            }

            val short = spec.routeShortName.ifBlank { spec.routeId }.trim()
            val colorHex = GtfsTimeParser.parseRouteColor(spec.routeColor, short)
            results.add(
                ReachableRoute(
                    key = "${spec.routeId}_${spec.directionId ?: "d"}_${results.size}",
                    routeId = spec.routeId,
                    shortName = short,
                    longName = spec.routeLongName.trim().ifEmpty {
                        "${tr(AppLanguageState.current, "Linka", "Line")} $short"
                    },
                    colorHex = colorHex,
                    destinationName = destination,
                    estimatedMinutes = durationMin,
                    onwardStops = diagramStops,
                    keyStops = NearbyStopClusterer.buildKeyStops(diagramStops)
                )
            )
        }

        results
            .groupBy { route -> "${route.routeId}_${route.destinationName.uppercase(Locale.ROOT)}" }
            .values
            .map { candidates -> candidates.maxBy { it.onwardStops.size } }
            .sortedWith(
                compareBy<ReachableRoute>(
                    { TitsaBusLineFilter.naturalRouteSortKey(it.shortName).first },
                    { TitsaBusLineFilter.naturalRouteSortKey(it.shortName).second },
                    { it.destinationName }
                )
            )
    }

    suspend fun pickRandomDemoPoint(
        previousPoint: GeoPoint?,
        random: Random = Random.Default
    ): GeoPoint = withContext(Dispatchers.IO) {
        val tenerifeStops = gtfsDao.getStopsWithCoordinates().filter { stop ->
            val lat = stop.stopLat ?: return@filter false
            val lon = stop.stopLon ?: return@filter false
            TenerifeGeoHelper.isOnTenerife(GeoPoint(lat, lon))
        }

        if (tenerifeStops.isEmpty()) {
            return@withContext NearbyDemoFallback.pickRandomDemoPoint(previousPoint, random)
        }

        val candidatePool = if (previousPoint != null) {
            tenerifeStops.filter { stop ->
                StopGroupingHelper.distanceMeters(
                    stop.stopLat!!,
                    stop.stopLon!!,
                    previousPoint.latitude,
                    previousPoint.longitude
                ) > 3_000.0
            }.ifEmpty { tenerifeStops }
        } else {
            tenerifeStops
        }

        val sample = candidatePool.shuffled(random).take(15)
        val rowsByStopId = gtfsDao.getDepartingBusRoutesForStops(sample.map { it.stopId })
            .filter { TitsaBusLineFilter.isBusRoute(it.routeType, it.routeShortName, it.routeLongName) }
            .groupBy { it.stopId }

        val anchorStop = sample.firstOrNull { rowsByStopId[it.stopId].orEmpty().isNotEmpty() }
            ?: return@withContext NearbyDemoFallback.pickRandomDemoPoint(previousPoint, random)

        TenerifeGeoHelper.randomPointNear(
            anchor = GeoPoint(anchorStop.stopLat!!, anchorStop.stopLon!!),
            minMeters = 70.0,
            maxMeters = 360.0,
            random = random
        )
    }

    private fun mapToDiagramStops(rows: List<RawTripStopRow>): List<RouteDiagramStop> {
        return rows.map { row ->
            val name = row.stopName.ifBlank { row.stopCode ?: row.stopId }
            RouteDiagramStop(
                stopId = row.stopId,
                stopCode = row.stopCode?.takeIf { it.isNotBlank() } ?: row.stopId,
                name = name,
                isTransferHub = TitsaBusLineFilter.isTransferStopName(name),
                platformCode = row.platformCode?.takeIf { it.isNotBlank() },
                sequence = row.stopSequence,
                latitude = row.stopLat,
                longitude = row.stopLon
            )
        }
    }

    private companion object {
        const val SCAN_BATCH_SIZE = 45
        const val MAX_PHYSICAL_STOPS_SCAN = 450
        const val MAX_ROUTES_TO_EXPAND = 24
    }
}
