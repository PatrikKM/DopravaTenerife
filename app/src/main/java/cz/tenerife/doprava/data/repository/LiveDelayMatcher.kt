package cz.tenerife.doprava.data.repository

import cz.tenerife.doprava.core.model.Departure
import cz.tenerife.doprava.core.model.RouteStop
import cz.tenerife.doprava.core.model.UpcomingTrip
import cz.tenerife.doprava.data.remote.LiveDepartureEstimate
import cz.tenerife.doprava.data.remote.LiveStopSnapshot
import java.text.Normalizer
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Pairs live scraped TITSA countdowns with planned GTFS departures and computes delays.
 */
object LiveDelayMatcher {

    private const val MIN_WINDOW_MINUTES = -5L
    private const val MAX_WINDOW_MINUTES = 45L
    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val STOP_WORDS = setOf("de", "la", "las", "el", "los", "por", "en", "y", "express", "intercambiador", "estacion")

    fun merge(
        gtfsDepartures: List<Departure>,
        snapshot: LiveStopSnapshot?
    ): List<Departure> {
        if (snapshot == null || snapshot.estimates.isEmpty() || gtfsDepartures.isEmpty()) {
            return gtfsDepartures
        }

        val assignments = matchAssignments(gtfsDepartures, snapshot)

        return gtfsDepartures.mapIndexed { index, departure ->
            val estimate = assignments[index] ?: return@mapIndexed departure
            val delayMinutes = computeDelayMinutes(
                scheduled = departure.scheduledDeparture,
                fetchedAt = snapshot.fetchedAt,
                liveMinutesUntil = estimate.minutesUntilDeparture
            )
            departure.copy(
                delayMinutes = delayMinutes,
                isLiveTracked = true,
                stops = shiftStops(departure.stops, delayMinutes)
            )
        }.sortedBy { it.estimatedDeparture }
    }

    fun applyLiveToDetail(
        departure: Departure,
        snapshot: LiveStopSnapshot?
    ): Departure {
        if (snapshot == null || snapshot.estimates.isEmpty()) {
            return departure
        }

        val mergedPrimary = merge(listOf(departure), snapshot).first()
        val updatedUpcoming = mergeUpcomingTrips(
            lineNumber = departure.lineNumber,
            destination = departure.destination,
            upcomingTrips = departure.upcomingTrips,
            snapshot = snapshot
        )

        return mergedPrimary.copy(upcomingTrips = updatedUpcoming)
    }

    private fun mergeUpcomingTrips(
        lineNumber: String,
        destination: String,
        upcomingTrips: List<UpcomingTrip>,
        snapshot: LiveStopSnapshot
    ): List<UpcomingTrip> {
        if (upcomingTrips.isEmpty()) return emptyList()

        val lineKey = normalizeLine(lineNumber)
        val candidates = snapshot.estimates.filter { normalizeLine(it.lineNumber) == lineKey }
        if (candidates.isEmpty()) return upcomingTrips

        val usedEstimates = HashSet<Int>()
        return upcomingTrips.map { trip ->
            val tripDestination = trip.destination ?: destination
            var bestEstimateIdx = -1
            var bestScore = Int.MIN_VALUE

            candidates.forEachIndexed { idx, est ->
                if (idx in usedEstimates) return@forEachIndexed
                val estimatedTime = estimateZdt(snapshot.fetchedAt, est.minutesUntilDeparture)
                val deltaMin = ChronoUnit.MINUTES.between(
                    trip.scheduledDeparture.truncatedTo(ChronoUnit.MINUTES),
                    estimatedTime
                )
                if (deltaMin in MIN_WINDOW_MINUTES..MAX_WINDOW_MINUTES) {
                    val destScore = destinationSimilarity(tripDestination, est.destination)
                    val score = destScore - abs(deltaMin).toInt()
                    if (score > bestScore) {
                        bestScore = score
                        bestEstimateIdx = idx
                    }
                }
            }

            if (bestEstimateIdx != -1) {
                usedEstimates.add(bestEstimateIdx)
                val matched = candidates[bestEstimateIdx]
                val delayMinutes = computeDelayMinutes(
                    scheduled = trip.scheduledDeparture,
                    fetchedAt = snapshot.fetchedAt,
                    liveMinutesUntil = matched.minutesUntilDeparture
                )
                trip.copy(
                    delayMinutes = delayMinutes,
                    isLiveTracked = true,
                    stops = shiftStops(trip.stops, delayMinutes)
                )
            } else {
                trip
            }
        }
    }

    private fun matchAssignments(
        departures: List<Departure>,
        snapshot: LiveStopSnapshot
    ): Map<Int, LiveDepartureEstimate> {
        data class CandidatePair(
            val departureIndex: Int,
            val estimateIndex: Int,
            val score: Int
        )

        val pairs = ArrayList<CandidatePair>()
        departures.forEachIndexed { depIndex, departure ->
            val depLine = normalizeLine(departure.lineNumber)
            val plannedMin = departure.scheduledDeparture.truncatedTo(ChronoUnit.MINUTES)

            snapshot.estimates.forEachIndexed { estIndex, estimate ->
                if (normalizeLine(estimate.lineNumber) != depLine) return@forEachIndexed
                val estimatedMin = estimateZdt(snapshot.fetchedAt, estimate.minutesUntilDeparture)
                val deltaMin = ChronoUnit.MINUTES.between(plannedMin, estimatedMin)
                if (deltaMin in MIN_WINDOW_MINUTES..MAX_WINDOW_MINUTES) {
                    val similarity = destinationSimilarity(departure.destination, estimate.destination)
                    val score = similarity - abs(deltaMin).toInt()
                    pairs.add(CandidatePair(depIndex, estIndex, score))
                }
            }
        }

        pairs.sortByDescending { it.score }

        val assignedDepartures = HashSet<Int>()
        val assignedEstimates = HashSet<Int>()
        val result = HashMap<Int, LiveDepartureEstimate>()

        for (pair in pairs) {
            if (pair.departureIndex in assignedDepartures || pair.estimateIndex in assignedEstimates) {
                continue
            }
            assignedDepartures.add(pair.departureIndex)
            assignedEstimates.add(pair.estimateIndex)
            result[pair.departureIndex] = snapshot.estimates[pair.estimateIndex]
        }

        return result
    }

    internal fun computeDelayMinutes(
        scheduled: ZonedDateTime,
        fetchedAt: ZonedDateTime,
        liveMinutesUntil: Int
    ): Int {
        val estimated = fetchedAt.plusMinutes(liveMinutesUntil.coerceAtLeast(0).toLong())
        val diffSeconds = ChronoUnit.SECONDS.between(scheduled, estimated)
        if (diffSeconds < 60L) {
            return 0
        }
        return (diffSeconds / 60L).toInt()
    }

    private fun estimateZdt(fetchedAt: ZonedDateTime, minutesUntil: Int): ZonedDateTime {
        return fetchedAt.truncatedTo(ChronoUnit.MINUTES)
            .plusMinutes(minutesUntil.coerceAtLeast(0).toLong())
    }

    private fun shiftStops(stops: List<RouteStop>, delayMinutes: Int): List<RouteStop> {
        if (stops.isEmpty() || delayMinutes <= 0) return stops
        val delayLong = delayMinutes.toLong()
        return stops.map { stop ->
            stop.copy(estimatedTime = stop.scheduledTime.plusMinutes(delayLong))
        }
    }

    internal fun normalizeLine(line: String): String {
        val cleaned = line.trim().uppercase()
        return cleaned.trimStart('0').ifEmpty { cleaned }
    }

    private fun destinationSimilarity(a: String, b: String): Int {
        val tokensA = tokenize(a)
        val tokensB = tokenize(b)
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0
        val overlap = tokensA.intersect(tokensB).size
        return overlap * 25
    }

    private fun tokenize(text: String): Set<String> {
        val normalized = DIACRITICS_REGEX.replace(
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD),
            ""
        )
        return normalized
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && it !in STOP_WORDS }
            .toSet()
    }
}
