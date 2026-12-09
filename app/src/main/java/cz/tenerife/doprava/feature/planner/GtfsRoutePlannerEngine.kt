package cz.tenerife.doprava.feature.planner

import cz.tenerife.doprava.data.gtfs.GtfsTimeParser
import cz.tenerife.doprava.data.gtfs.StopGroupingHelper
import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import cz.tenerife.doprava.data.local.gtfs.RawCandidateTripStopRow
import cz.tenerife.doprava.data.local.gtfs.RawDirectLegRow
import cz.tenerife.doprava.data.local.gtfs.RawTripStopTimeRow
import cz.tenerife.doprava.feature.lines.TitsaBusLineFilter
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Pure Kotlin multi-leg GTFS route planning engine supporting:
 * - Direct (0-transfer) trips
 * - 1-transfer trips (same stop, interchange bays, opposite-road sibling poles, or <250m walk)
 * - Hub-bridged 2-transfer trips (`Origin -> Hub1 -> Hub2 -> Destination`)
 * - Post-midnight GTFS service times (`>= 24:00:00`) across service-day boundaries
 * - Smart `(T)` transfer hub preference and Pareto pruning
 */
class GtfsRoutePlannerEngine {

    /**
     * Candidate leg paired with its relative `absSeconds` from `baseDate 00:00:00`
     * so trips across midnight or tomorrow's service day compare directly.
     */
    data class TimedCandidateTrip(
        val dayOffset: Int,
        val serviceDate: LocalDate,
        val row: RawCandidateTripStopRow
    ) {
        val absArrivalSeconds: Long
            get() = dayOffset * SECONDS_PER_DAY + row.arrivalSeconds.toLong()

        val absDepartureSeconds: Long
            get() = dayOffset * SECONDS_PER_DAY + row.departureSeconds.toLong()
    }

    data class TimedDirectRow(
        val dayOffset: Int,
        val serviceDate: LocalDate,
        val row: RawDirectLegRow
    ) {
        val absDepartureSeconds: Long
            get() = dayOffset * SECONDS_PER_DAY + row.boardDepartureSeconds.toLong()

        val absArrivalSeconds: Long
            get() = dayOffset * SECONDS_PER_DAY + row.alightArrivalSeconds.toLong()
    }

    data class TimedBridgeLeg(
        val leg: ItineraryLegCandidate
    )

    data class TransferLink(
        val targetStopId: String,
        val walkDistanceMeters: Int,
        val minTransferSeconds: Int,
        val isSameStopOrParent: Boolean,
        val isMajorHub: Boolean
    )

    data class ItineraryLegCandidate(
        val tripId: String,
        val dayOffset: Int,
        val serviceDate: LocalDate,
        val routeId: String,
        val routeShortName: String,
        val routeLongName: String,
        val routeColor: String?,
        val tripHeadsign: String?,
        val directionId: Int?,
        val boardingStopId: String,
        val boardingSequence: Int,
        val absDepartureSeconds: Long,
        val alightingStopId: String,
        val alightingSequence: Int,
        val absArrivalSeconds: Long
    )

    data class TransferSpec(
        val arrivalStopId: String,
        val departureStopId: String,
        val waitMinutes: Int,
        val walkDistanceMeters: Int,
        val isMajorHub: Boolean
    )

    data class ItineraryCandidate(
        val legs: List<ItineraryLegCandidate>,
        val transfers: List<TransferSpec>,
        val isNextDay: Boolean
    ) {
        val departureSeconds: Long get() = legs.first().absDepartureSeconds
        val arrivalSeconds: Long get() = legs.last().absArrivalSeconds
        val transferCount: Int get() = transfers.size
    }

    class TransferIndex(
        val stopsById: Map<String, GtfsStopEntity>
    ) {
        private val spatialBuckets = HashMap<Long, MutableList<GtfsStopEntity>>()
        private val clusterByStopId = HashMap<String, String>()
        private val hubFlagByStopId = HashMap<String, Boolean>()
        private val linkCache = HashMap<String, List<TransferLink>>()

        init {
            val stops = stopsById.values.toList()
            for (stop in stops) {
                hubFlagByStopId[stop.stopId] = isMajorTransferHub(stop.stopName)
                val lat = stop.stopLat
                val lon = stop.stopLon
                if (lat != null && lon != null) {
                    val key = bucketKey(latBucket(lat), lonBucket(lon))
                    spatialBuckets.getOrPut(key) { ArrayList() }.add(stop)
                }
            }

            // Group explicit parent/child hierarchies first.
            val parentGroups = HashMap<String, MutableList<GtfsStopEntity>>()
            for (stop in stops) {
                val parent = stop.parentStation?.trim()?.takeIf { it.isNotEmpty() }
                val groupKey = parent ?: stop.stopId
                parentGroups.getOrPut(groupKey) { ArrayList() }.add(stop)
            }
            for ((groupKey, members) in parentGroups) {
                val canonical = members.minOf { it.stopId }
                for (member in members) {
                    clusterByStopId[member.stopId] = canonical
                }
                if (groupKey in stopsById) {
                    clusterByStopId[groupKey] = canonical
                }
            }
        }

        fun isMajorHub(stopId: String): Boolean = hubFlagByStopId[stopId] == true

        fun clusterKey(stopId: String): String = clusterByStopId[stopId] ?: stopId

        fun nearbyTransferLinks(fromStopId: String): List<TransferLink> {
            return linkCache.getOrPut(fromStopId) {
                computeTransferLinks(fromStopId)
            }
        }

        private fun computeTransferLinks(fromStopId: String): List<TransferLink> {
            val origin = stopsById[fromStopId]
                ?: return listOf(
                    TransferLink(
                        targetStopId = fromStopId,
                        walkDistanceMeters = 0,
                        minTransferSeconds = SAME_STOP_MIN_TRANSFER_SECONDS,
                        isSameStopOrParent = true,
                        isMajorHub = isMajorHub(fromStopId)
                    )
                )

            val results = LinkedHashMap<String, TransferLink>()
            results[fromStopId] = TransferLink(
                targetStopId = fromStopId,
                walkDistanceMeters = 0,
                minTransferSeconds = SAME_STOP_MIN_TRANSFER_SECONDS,
                isSameStopOrParent = true,
                isMajorHub = isMajorHub(fromStopId)
            )

            // 1. Same parent station members (Dársenas inside an Intercambiador)
            val originCluster = clusterKey(fromStopId)
            for ((candidateId, candidate) in stopsById) {
                if (candidateId == fromStopId) continue
                val sameParent = shareParentHierarchy(origin, candidate) ||
                    clusterKey(candidateId) == originCluster
                if (sameParent) {
                    val walkMeters = distanceOrZero(origin, candidate)
                    results[candidateId] = TransferLink(
                        targetStopId = candidateId,
                        walkDistanceMeters = walkMeters,
                        minTransferSeconds = SAME_STOP_MIN_TRANSFER_SECONDS,
                        isSameStopOrParent = true,
                        isMajorHub = isMajorHub(fromStopId) || isMajorHub(candidateId)
                    )
                }
            }

            // 2. Spatial neighbors within MAX_WALK_TRANSFER_METERS (or sibling stops up to 500m)
            val lat = origin.stopLat
            val lon = origin.stopLon
            if (lat != null && lon != null) {
                val bLat = latBucket(lat)
                val bLon = lonBucket(lon)
                for (dLat in -2..2) {
                    for (dLon in -2..2) {
                        val bucket = spatialBuckets[bucketKey(bLat + dLat, bLon + dLon)] ?: continue
                        for (candidate in bucket) {
                            if (candidate.stopId == fromStopId || candidate.stopId in results) continue
                            val cLat = candidate.stopLat ?: continue
                            val cLon = candidate.stopLon ?: continue
                            val dist = StopGroupingHelper.distanceMeters(lat, lon, cLat, cLon)
                            val isSibling = StopGroupingHelper.isSiblingStop(origin, candidate)
                            val maxAllowed = if (isSibling) {
                                StopGroupingHelper.MAX_SIBLING_DISTANCE_METERS
                            } else {
                                MAX_WALK_TRANSFER_METERS
                            }
                            if (dist <= maxAllowed) {
                                val walkMeters = dist.roundToInt()
                                results[candidate.stopId] = TransferLink(
                                    targetStopId = candidate.stopId,
                                    walkDistanceMeters = walkMeters,
                                    minTransferSeconds = computeWalkTransferMinSeconds(walkMeters),
                                    isSameStopOrParent = false,
                                    isMajorHub = isMajorHub(fromStopId) || isMajorHub(candidate.stopId)
                                )
                            }
                        }
                    }
                }
            }

            return results.values.toList()
        }

        private fun shareParentHierarchy(a: GtfsStopEntity, b: GtfsStopEntity): Boolean {
            val aParent = a.parentStation?.trim()?.takeIf { it.isNotEmpty() }
            val bParent = b.parentStation?.trim()?.takeIf { it.isNotEmpty() }
            return aParent == b.stopId ||
                bParent == a.stopId ||
                (aParent != null && aParent == bParent)
        }

        private fun distanceOrZero(a: GtfsStopEntity, b: GtfsStopEntity): Int {
            val aLat = a.stopLat ?: return 0
            val aLon = a.stopLon ?: return 0
            val bLat = b.stopLat ?: return 0
            val bLon = b.stopLon ?: return 0
            return StopGroupingHelper.distanceMeters(aLat, aLon, bLat, bLon).roundToInt()
        }

        private fun latBucket(lat: Double): Int = floor(lat / SPATIAL_BUCKET_DEGREES).toInt()
        private fun lonBucket(lon: Double): Int = floor(lon / SPATIAL_BUCKET_DEGREES).toInt()
        private fun bucketKey(bLat: Int, bLon: Int): Long =
            (bLat.toLong() shl 32) xor (bLon.toLong() and 0xFFFF_FFFFL)
    }

    fun buildTransferIndex(stopsById: Map<String, GtfsStopEntity>): TransferIndex {
        return TransferIndex(stopsById)
    }

    fun planDirectCandidates(
        directRows: List<TimedDirectRow>
    ): List<ItineraryCandidate> {
        return directRows
            .filter { row ->
                TitsaBusLineFilter.isBusRoute(3, row.row.routeShortName, row.row.routeLongName) &&
                    row.absArrivalSeconds > row.absDepartureSeconds
            }
            .map { timed ->
                val row = timed.row
                ItineraryCandidate(
                    legs = listOf(
                        ItineraryLegCandidate(
                            tripId = row.tripId,
                            dayOffset = timed.dayOffset,
                            serviceDate = timed.serviceDate,
                            routeId = row.routeId,
                            routeShortName = row.routeShortName,
                            routeLongName = row.routeLongName,
                            routeColor = row.routeColor,
                            tripHeadsign = row.tripHeadsign,
                            directionId = row.directionId,
                            boardingStopId = row.boardStopId,
                            boardingSequence = row.boardSequence,
                            absDepartureSeconds = timed.absDepartureSeconds,
                            alightingStopId = row.alightStopId,
                            alightingSequence = row.alightSequence,
                            absArrivalSeconds = timed.absArrivalSeconds
                        )
                    ),
                    transfers = emptyList(),
                    isNextDay = timed.dayOffset > 0
                )
            }
    }

    fun planOneTransferCandidates(
        leg1Trips: List<TimedCandidateTrip>,
        leg1StopTimesByTripId: Map<String, List<RawTripStopTimeRow>>,
        leg2Trips: List<TimedCandidateTrip>,
        leg2StopTimesByTripId: Map<String, List<RawTripStopTimeRow>>,
        transferIndex: TransferIndex,
        maxWaitSeconds: Int = DEFAULT_MAX_TRANSFER_WAIT_SECONDS
    ): List<ItineraryCandidate> {
        if (leg1Trips.isEmpty() || leg2Trips.isEmpty()) return emptyList()

        // Index all valid Leg 2 boarding points by stopId for fast intersection.
        val leg2BoardingsByStopId = HashMap<String, MutableList<Leg2BoardingOption>>()
        for (leg2 in leg2Trips) {
            if (!TitsaBusLineFilter.isBusRoute(3, leg2.row.routeShortName, leg2.row.routeLongName)) {
                continue
            }
            val stopTimes = leg2StopTimesByTripId[leg2.row.tripId] ?: continue
            for (st in stopTimes) {
                if (st.stopSequence >= leg2.row.stopSequence) break
                if (st.pickupType == 1) continue
                val absBoardSec = leg2.dayOffset * SECONDS_PER_DAY + st.departureSeconds.toLong()
                if (absBoardSec >= leg2.absArrivalSeconds) continue
                leg2BoardingsByStopId
                    .getOrPut(st.stopId) { ArrayList() }
                    .add(Leg2BoardingOption(leg2 = leg2, stopTime = st, absBoardSeconds = absBoardSec))
            }
        }
        if (leg2BoardingsByStopId.isEmpty()) return emptyList()

        // For each unique (leg1 instance, leg2 instance), pick the smartest single transfer point.
        val bestByTripPair = HashMap<String, ScoredTransferItinerary>()

        for (leg1 in leg1Trips) {
            if (!TitsaBusLineFilter.isBusRoute(3, leg1.row.routeShortName, leg1.row.routeLongName)) {
                continue
            }
            val stopTimes1 = leg1StopTimesByTripId[leg1.row.tripId] ?: continue
            for (st1 in stopTimes1) {
                if (st1.stopSequence <= leg1.row.stopSequence) continue
                if (st1.dropOffType == 1) continue
                val absAlightSec = leg1.dayOffset * SECONDS_PER_DAY + st1.arrivalSeconds.toLong()
                if (absAlightSec <= leg1.absDepartureSeconds) continue

                val links = transferIndex.nearbyTransferLinks(st1.stopId)
                for (link in links) {
                    val options = leg2BoardingsByStopId[link.targetStopId] ?: continue
                    for (opt in options) {
                        if (opt.leg2.row.tripId == leg1.row.tripId) continue
                        // Prevent redundant re-boarding on the exact same line & direction at a non-hub
                        if (opt.leg2.row.routeId == leg1.row.routeId &&
                            opt.leg2.row.directionId == leg1.row.directionId &&
                            !link.isMajorHub
                        ) {
                            continue
                        }
                        // Also reject trivial zero-progress loop back to origin station
                        if (transferIndex.clusterKey(opt.leg2.row.stopId) ==
                            transferIndex.clusterKey(leg1.row.stopId)
                        ) {
                            continue
                        }

                        val waitSec = opt.absBoardSeconds - absAlightSec
                        if (waitSec < link.minTransferSeconds || waitSec > maxWaitSeconds) continue

                        val waitMinutes = (waitSec / 60L).toInt().coerceAtLeast(1)
                        val score = scoreTransferChoice(
                            link = link,
                            waitMinutes = waitMinutes,
                            arrivalSeconds = opt.leg2.absArrivalSeconds
                        )

                        val pairKey = "${leg1.dayOffset}:${leg1.row.tripId}:${leg1.row.stopSequence}" +
                            "|${opt.leg2.dayOffset}:${opt.leg2.row.tripId}:${opt.leg2.row.stopSequence}"

                        val existing = bestByTripPair[pairKey]
                        if (existing == null || score > existing.score) {
                            val candidate = ItineraryCandidate(
                                legs = listOf(
                                    ItineraryLegCandidate(
                                        tripId = leg1.row.tripId,
                                        dayOffset = leg1.dayOffset,
                                        serviceDate = leg1.serviceDate,
                                        routeId = leg1.row.routeId,
                                        routeShortName = leg1.row.routeShortName,
                                        routeLongName = leg1.row.routeLongName,
                                        routeColor = leg1.row.routeColor,
                                        tripHeadsign = leg1.row.tripHeadsign,
                                        directionId = leg1.row.directionId,
                                        boardingStopId = leg1.row.stopId,
                                        boardingSequence = leg1.row.stopSequence,
                                        absDepartureSeconds = leg1.absDepartureSeconds,
                                        alightingStopId = st1.stopId,
                                        alightingSequence = st1.stopSequence,
                                        absArrivalSeconds = absAlightSec
                                    ),
                                    ItineraryLegCandidate(
                                        tripId = opt.leg2.row.tripId,
                                        dayOffset = opt.leg2.dayOffset,
                                        serviceDate = opt.leg2.serviceDate,
                                        routeId = opt.leg2.row.routeId,
                                        routeShortName = opt.leg2.row.routeShortName,
                                        routeLongName = opt.leg2.row.routeLongName,
                                        routeColor = opt.leg2.row.routeColor,
                                        tripHeadsign = opt.leg2.row.tripHeadsign,
                                        directionId = opt.leg2.row.directionId,
                                        boardingStopId = opt.stopTime.stopId,
                                        boardingSequence = opt.stopTime.stopSequence,
                                        absDepartureSeconds = opt.absBoardSeconds,
                                        alightingStopId = opt.leg2.row.stopId,
                                        alightingSequence = opt.leg2.row.stopSequence,
                                        absArrivalSeconds = opt.leg2.absArrivalSeconds
                                    )
                                ),
                                transfers = listOf(
                                    TransferSpec(
                                        arrivalStopId = st1.stopId,
                                        departureStopId = opt.stopTime.stopId,
                                        waitMinutes = waitMinutes,
                                        walkDistanceMeters = link.walkDistanceMeters,
                                        isMajorHub = link.isMajorHub
                                    )
                                ),
                                isNextDay = leg1.dayOffset > 0
                            )
                            bestByTripPair[pairKey] = ScoredTransferItinerary(score, candidate)
                        }
                    }
                }
            }
        }

        return bestByTripPair.values.map { it.candidate }
    }

    /**
     * Hub-bridged 2-transfer search: Origin -> Hub1 -> (trunk direct bridge leg) -> Hub2 -> Destination.
     */
    fun planTwoTransferCandidates(
        leg1Trips: List<TimedCandidateTrip>,
        leg1StopTimesByTripId: Map<String, List<RawTripStopTimeRow>>,
        bridgeLegs: List<TimedDirectRow>,
        leg3Trips: List<TimedCandidateTrip>,
        leg3StopTimesByTripId: Map<String, List<RawTripStopTimeRow>>,
        transferIndex: TransferIndex,
        maxWaitSeconds: Int = EXTENDED_MAX_TRANSFER_WAIT_SECONDS
    ): List<ItineraryCandidate> {
        if (leg1Trips.isEmpty() || bridgeLegs.isEmpty() || leg3Trips.isEmpty()) return emptyList()

        // 1. Index Hub1 arrivals from Leg 1 grouped by target transfer stopId.
        val leg1ArrivalsAtStop = HashMap<String, MutableList<Leg1HubArrival>>()
        for (leg1 in leg1Trips) {
            if (!TitsaBusLineFilter.isBusRoute(3, leg1.row.routeShortName, leg1.row.routeLongName)) continue
            val stopTimes = leg1StopTimesByTripId[leg1.row.tripId] ?: continue
            for (st in stopTimes) {
                if (st.stopSequence <= leg1.row.stopSequence || st.dropOffType == 1) continue
                if (!transferIndex.isMajorHub(st.stopId)) continue
                val absAlight = leg1.dayOffset * SECONDS_PER_DAY + st.arrivalSeconds.toLong()
                if (absAlight <= leg1.absDepartureSeconds) continue

                for (link in transferIndex.nearbyTransferLinks(st.stopId)) {
                    leg1ArrivalsAtStop
                        .getOrPut(link.targetStopId) { ArrayList() }
                        .add(
                            Leg1HubArrival(
                                leg1 = leg1,
                                stopTime = st,
                                absAlightSeconds = absAlight,
                                transferLink = link
                            )
                        )
                }
            }
        }
        if (leg1ArrivalsAtStop.isEmpty()) return emptyList()

        // 2. Index Hub2 departures onto Leg 3 grouped by arrival stopId (target of link from Hub2).
        val leg3DeparturesByOriginStop = HashMap<String, MutableList<Leg2BoardingOption>>()
        for (leg3 in leg3Trips) {
            if (!TitsaBusLineFilter.isBusRoute(3, leg3.row.routeShortName, leg3.row.routeLongName)) continue
            val stopTimes = leg3StopTimesByTripId[leg3.row.tripId] ?: continue
            for (st in stopTimes) {
                if (st.stopSequence >= leg3.row.stopSequence || st.pickupType == 1) continue
                if (!transferIndex.isMajorHub(st.stopId)) continue
                val absBoard = leg3.dayOffset * SECONDS_PER_DAY + st.departureSeconds.toLong()
                if (absBoard >= leg3.absArrivalSeconds) continue
                leg3DeparturesByOriginStop
                    .getOrPut(st.stopId) { ArrayList() }
                    .add(Leg2BoardingOption(leg2 = leg3, stopTime = st, absBoardSeconds = absBoard))
            }
        }
        if (leg3DeparturesByOriginStop.isEmpty()) return emptyList()

        val bestByCombo = HashMap<String, ScoredTransferItinerary>()

        for (bridge in bridgeLegs) {
            if (!TitsaBusLineFilter.isBusRoute(3, bridge.row.routeShortName, bridge.row.routeLongName)) continue
            if (bridge.absArrivalSeconds <= bridge.absDepartureSeconds) continue

            val firstArrivals = leg1ArrivalsAtStop[bridge.row.boardStopId] ?: continue
            // Pick earliest departing Leg 1 option reaching Hub1 cleanly for this bridge leg.
            val bestLeg1 = firstArrivals
                .filter { arrival ->
                    arrival.leg1.row.tripId != bridge.row.tripId &&
                        arrival.leg1.row.routeId != bridge.row.routeId &&
                        (bridge.absDepartureSeconds - arrival.absAlightSeconds) in
                        arrival.transferLink.minTransferSeconds.toLong()..maxWaitSeconds.toLong()
                }
                .maxByOrNull { arrival ->
                    val waitMin = ((bridge.absDepartureSeconds - arrival.absAlightSeconds) / 60L).toInt()
                    scoreTransferChoice(
                        link = arrival.transferLink,
                        waitMinutes = waitMin,
                        arrivalSeconds = bridge.absArrivalSeconds
                    ) + arrival.leg1.absDepartureSeconds // prefer departing later if arriving at same bridge!
                }
                ?: continue

            // Now find earliest reaching Leg 3 from bridge's alighting Hub2.
            val hub2Links = transferIndex.nearbyTransferLinks(bridge.row.alightStopId)
            var bestLeg3Match: Pair<Leg2BoardingOption, TransferLink>? = null
            for (link in hub2Links) {
                val options = leg3DeparturesByOriginStop[link.targetStopId] ?: continue
                for (opt in options) {
                    if (opt.leg2.row.tripId == bridge.row.tripId ||
                        opt.leg2.row.tripId == bestLeg1.leg1.row.tripId
                    ) {
                        continue
                    }
                    if (opt.leg2.row.routeId == bridge.row.routeId) continue
                    val waitSec = opt.absBoardSeconds - bridge.absArrivalSeconds
                    if (waitSec in link.minTransferSeconds.toLong()..maxWaitSeconds.toLong()) {
                        val currentBest = bestLeg3Match
                        if (currentBest == null ||
                            opt.leg2.absArrivalSeconds < currentBest.first.leg2.absArrivalSeconds
                        ) {
                            bestLeg3Match = opt to link
                        }
                    }
                }
            }

            val (bestLeg3, hub2Link) = bestLeg3Match ?: continue

            val wait1Min = ((bridge.absDepartureSeconds - bestLeg1.absAlightSeconds) / 60L).toInt().coerceAtLeast(1)
            val wait2Min = ((bestLeg3.absBoardSeconds - bridge.absArrivalSeconds) / 60L).toInt().coerceAtLeast(1)

            val candidate = ItineraryCandidate(
                legs = listOf(
                    ItineraryLegCandidate(
                        tripId = bestLeg1.leg1.row.tripId,
                        dayOffset = bestLeg1.leg1.dayOffset,
                        serviceDate = bestLeg1.leg1.serviceDate,
                        routeId = bestLeg1.leg1.row.routeId,
                        routeShortName = bestLeg1.leg1.row.routeShortName,
                        routeLongName = bestLeg1.leg1.row.routeLongName,
                        routeColor = bestLeg1.leg1.row.routeColor,
                        tripHeadsign = bestLeg1.leg1.row.tripHeadsign,
                        directionId = bestLeg1.leg1.row.directionId,
                        boardingStopId = bestLeg1.leg1.row.stopId,
                        boardingSequence = bestLeg1.leg1.row.stopSequence,
                        absDepartureSeconds = bestLeg1.leg1.absDepartureSeconds,
                        alightingStopId = bestLeg1.stopTime.stopId,
                        alightingSequence = bestLeg1.stopTime.stopSequence,
                        absArrivalSeconds = bestLeg1.absAlightSeconds
                    ),
                    ItineraryLegCandidate(
                        tripId = bridge.row.tripId,
                        dayOffset = bridge.dayOffset,
                        serviceDate = bridge.serviceDate,
                        routeId = bridge.row.routeId,
                        routeShortName = bridge.row.routeShortName,
                        routeLongName = bridge.row.routeLongName,
                        routeColor = bridge.row.routeColor,
                        tripHeadsign = bridge.row.tripHeadsign,
                        directionId = bridge.row.directionId,
                        boardingStopId = bridge.row.boardStopId,
                        boardingSequence = bridge.row.boardSequence,
                        absDepartureSeconds = bridge.absDepartureSeconds,
                        alightingStopId = bridge.row.alightStopId,
                        alightingSequence = bridge.row.alightSequence,
                        absArrivalSeconds = bridge.absArrivalSeconds
                    ),
                    ItineraryLegCandidate(
                        tripId = bestLeg3.leg2.row.tripId,
                        dayOffset = bestLeg3.leg2.dayOffset,
                        serviceDate = bestLeg3.leg2.serviceDate,
                        routeId = bestLeg3.leg2.row.routeId,
                        routeShortName = bestLeg3.leg2.row.routeShortName,
                        routeLongName = bestLeg3.leg2.row.routeLongName,
                        routeColor = bestLeg3.leg2.row.routeColor,
                        tripHeadsign = bestLeg3.leg2.row.tripHeadsign,
                        directionId = bestLeg3.leg2.row.directionId,
                        boardingStopId = bestLeg3.stopTime.stopId,
                        boardingSequence = bestLeg3.stopTime.stopSequence,
                        absDepartureSeconds = bestLeg3.absBoardSeconds,
                        alightingStopId = bestLeg3.leg2.row.stopId,
                        alightingSequence = bestLeg3.leg2.row.stopSequence,
                        absArrivalSeconds = bestLeg3.leg2.absArrivalSeconds
                    )
                ),
                transfers = listOf(
                    TransferSpec(
                        arrivalStopId = bestLeg1.stopTime.stopId,
                        departureStopId = bridge.row.boardStopId,
                        waitMinutes = wait1Min,
                        walkDistanceMeters = bestLeg1.transferLink.walkDistanceMeters,
                        isMajorHub = true
                    ),
                    TransferSpec(
                        arrivalStopId = bridge.row.alightStopId,
                        departureStopId = bestLeg3.stopTime.stopId,
                        waitMinutes = wait2Min,
                        walkDistanceMeters = hub2Link.walkDistanceMeters,
                        isMajorHub = true
                    )
                ),
                isNextDay = bestLeg1.leg1.dayOffset > 0
            )

            val comboKey = "${bestLeg1.leg1.dayOffset}:${bestLeg1.leg1.row.tripId}" +
                "|${bridge.dayOffset}:${bridge.row.tripId}" +
                "|${bestLeg3.leg2.dayOffset}:${bestLeg3.leg2.row.tripId}"
            val score = -candidate.arrivalSeconds - (wait1Min + wait2Min) * 20L
            val existing = bestByCombo[comboKey]
            if (existing == null || score > existing.score) {
                bestByCombo[comboKey] = ScoredTransferItinerary(score, candidate)
            }
        }

        return bestByCombo.values.map { it.candidate }
    }

    /**
     * Deduplicates, prunes strictly dominated itineraries (preserving direct rides),
     * and orders results by comfort-adjusted arrival time.
     */
    fun rankAndSelectCandidates(
        candidates: List<ItineraryCandidate>,
        minDepartureEpochSeconds: Long? = null,
        maxResults: Int = DEFAULT_MAX_RESULTS
    ): List<ItineraryCandidate> {
        if (candidates.isEmpty()) return emptyList()

        // 1. Deduplicate identical route chains departing in the same minute, keeping earliest arrival / fewest transfers.
        val deduped = candidates
            .groupBy { cand ->
                val routeChain = cand.legs.joinToString(">") { leg ->
                    TitsaBusLineFilter.normalizeLineKey(leg.routeShortName)
                }
                val depMin = cand.departureSeconds / 60L
                "$routeChain@$depMin"
            }
            .values
            .map { group ->
                group.minWith(
                    compareBy<ItineraryCandidate>(
                        { it.transferCount },
                        { it.arrivalSeconds },
                        { it.transfers.sumOf { t -> t.walkDistanceMeters } }
                    )
                )
            }

        // 2. Pareto pruning: drop itinerary B if some itinerary A departs >= B's time,
        //    arrives <= B's arrival, and has <= B's transfer count.
        //    Also drop a slower transfer option if a direct option departs later and arrives earlier.
        val nonDominated = deduped.filter { b ->
            val strictlyDominated = deduped.any { a ->
                a !== b &&
                    a.departureSeconds >= b.departureSeconds &&
                    a.arrivalSeconds <= b.arrivalSeconds &&
                    a.transferCount <= b.transferCount &&
                    (a.departureSeconds > b.departureSeconds ||
                        a.arrivalSeconds < b.arrivalSeconds ||
                        a.transferCount < b.transferCount)
            }
            if (strictlyDominated) {
                // Keep best direct option even if another direct option was only slightly different, already caught above
                false
            } else {
                true
            }
        }

        // Sort primarily by comfort-weighted arrival (8 min weight per transfer) then departure.
        return nonDominated
            .sortedWith(
                compareBy<ItineraryCandidate>(
                    { it.isNextDay },
                    { it.arrivalSeconds + it.transferCount * TRANSFER_PENALTY_SECONDS },
                    { it.transferCount },
                    { it.departureSeconds }
                )
            )
            .take(maxResults)
    }

    private fun scoreTransferChoice(
        link: TransferLink,
        waitMinutes: Int,
        arrivalSeconds: Long
    ): Long {
        var score = -arrivalSeconds
        if (link.isMajorHub) score += 10_000L
        if (link.isSameStopOrParent) score += 2_500L
        if (link.walkDistanceMeters == 0) score += 1_000L
        score -= link.walkDistanceMeters * 4L
        score += when (waitMinutes) {
            in 5..20 -> 800L
            in 3..4 -> 300L
            else -> -(waitMinutes - 20).coerceAtLeast(0) * 15L
        }
        return score
    }

    private data class Leg2BoardingOption(
        val leg2: TimedCandidateTrip,
        val stopTime: RawTripStopTimeRow,
        val absBoardSeconds: Long
    )

    private data class Leg1HubArrival(
        val leg1: TimedCandidateTrip,
        val stopTime: RawTripStopTimeRow,
        val absAlightSeconds: Long,
        val transferLink: TransferLink
    )

    private data class ScoredTransferItinerary(
        val score: Long,
        val candidate: ItineraryCandidate
    )

    companion object {
        const val SECONDS_PER_DAY = 86_400L
        const val SAME_STOP_MIN_TRANSFER_SECONDS = 180
        const val DEFAULT_MAX_TRANSFER_WAIT_SECONDS = 5_400 // 90 min
        const val EXTENDED_MAX_TRANSFER_WAIT_SECONDS = 7_200 // 120 min
        const val MAX_WALK_TRANSFER_METERS = 250.0
        const val WALK_SPEED_METERS_PER_MIN = 65.0
        private const val SPATIAL_BUCKET_DEGREES = 0.0025
        private const val TRANSFER_PENALTY_SECONDS = 480L
        private const val DEFAULT_MAX_RESULTS = 6

        private val EXTRA_HUB_KEYWORDS = listOf(
            "LOS CRISTIANOS",
            "PUERTO DE LA CRUZ",
            "COSTA ADEJE",
            "LA LAGUNA",
            "SANTA CRUZ",
            "ICOD DE LOS VINOS",
            "LA OROTAVA",
            "GUIMAR"
        )

        fun computeWalkTransferMinSeconds(walkMeters: Int): Int {
            val walkMinutes = ceil(walkMeters.coerceAtLeast(0) / WALK_SPEED_METERS_PER_MIN).toInt()
            return maxOf(240, walkMinutes * 60 + 120)
        }

        fun isMajorTransferHub(stopName: String): Boolean {
            if (TitsaBusLineFilter.isTransferStopName(stopName)) return true
            val normalized = StopGroupingHelper.normalizeStopName(stopName)
            return EXTRA_HUB_KEYWORDS.any { keyword -> normalized.contains(keyword) }
        }
    }
}
