package cz.tenerife.doprava.data.gtfs

import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import java.text.Normalizer
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Represents a logical bus station grouping one or more physical GTFS stop poles
 * (e.g. opposite road-side platforms in both directions sharing the same name and proximity).
 */
data class StopSearchGroup(
    val primaryStop: GtfsStopEntity,
    val stops: List<GtfsStopEntity>
) {
    val displayName: String
        get() = stops
            .map { it.stopName.trim() }
            .filter { it.isNotEmpty() }
            .maxWithOrNull(
                compareBy<String>(
                    { hasDiacritics(it) },
                    { it.length }
                )
            )
            ?: primaryStop.stopName

    val allStopIds: List<String>
        get() = stops.map { it.stopId }.distinct()

    val allStopCodes: List<String>
        get() = stops.map { stop ->
            stop.stopCode?.trim()?.takeIf { it.isNotEmpty() } ?: stop.stopId
        }.distinct()

    val isBidirectional: Boolean
        get() = stops.size > 1

    private fun hasDiacritics(value: String): Boolean {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.containsMatchIn(decomposed)
    }

    private companion object {
        val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    }
}

/**
 * Helpers for accent-insensitive GTFS stop search and proximity-based pairing
 * of opposite-direction bus stops (where TITSA omits `parent_station`).
 */
object StopGroupingHelper {

    const val MAX_SIBLING_DISTANCE_METERS = 500.0
    const val LAT_DELTA_DEGREES = 0.005
    const val LON_DELTA_DEGREES = 0.006

    private const val EARTH_RADIUS_METERS = 6_371_000.0
    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val TERMINAL_SUFFIX_REGEX = Regex("\\s*\\(T\\)$")

    fun normalizeStopName(name: String): String {
        val decomposed = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
        val stripped = DIACRITICS_REGEX.replace(decomposed, "")
        return WHITESPACE_REGEX.replace(stripped.uppercase(), " ").trim()
    }

    fun normalizeForSiblingMatch(name: String): String {
        return TERMINAL_SUFFIX_REGEX.replace(normalizeStopName(name), "").trim()
    }

    fun distanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2).pow(2) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    fun isSiblingStop(
        anchor: GtfsStopEntity,
        candidate: GtfsStopEntity,
        maxDistanceMeters: Double = MAX_SIBLING_DISTANCE_METERS
    ): Boolean {
        if (anchor.stopId == candidate.stopId) return true

        val anchorParent = anchor.parentStation?.trim()?.takeIf { it.isNotEmpty() }
        val candidateParent = candidate.parentStation?.trim()?.takeIf { it.isNotEmpty() }
        if (anchorParent == candidate.stopId ||
            candidateParent == anchor.stopId ||
            (anchorParent != null && anchorParent == candidateParent)
        ) {
            return true
        }

        if (normalizeForSiblingMatch(anchor.stopName) != normalizeForSiblingMatch(candidate.stopName)) {
            return false
        }

        val aLat = anchor.stopLat ?: return false
        val aLon = anchor.stopLon ?: return false
        val cLat = candidate.stopLat ?: return false
        val cLon = candidate.stopLon ?: return false

        return distanceMeters(aLat, aLon, cLat, cLon) <= maxDistanceMeters
    }

    fun searchAndGroupStops(
        allStops: List<GtfsStopEntity>,
        query: String,
        limit: Int = 30
    ): List<StopSearchGroup> {
        val trimmed = query.trim()
        val normalizedQuery = normalizeStopName(trimmed)
        if (normalizedQuery.isEmpty() || allStops.isEmpty()) return emptyList()

        val normalizedTokens = normalizedQuery.split(' ').filter { it.isNotEmpty() }
        val directMatches = allStops.filter { stop ->
            matchesQueryTokens(stop.stopName, normalizedQuery, normalizedTokens) ||
                stop.stopId.contains(trimmed, ignoreCase = true) ||
                (stop.stopCode ?: "").contains(trimmed, ignoreCase = true)
        }
        if (directMatches.isEmpty()) return emptyList()

        val collectedById = LinkedHashMap<String, GtfsStopEntity>()
        for (match in directMatches) {
            collectedById[match.stopId] = match
        }
        for (match in directMatches) {
            for (candidate in allStops) {
                if (candidate.stopId !in collectedById && isSiblingStop(match, candidate)) {
                    collectedById[candidate.stopId] = candidate
                }
            }
        }

        val pool = collectedById.values.toList()
        val visited = HashSet<String>()
        val groups = ArrayList<StopSearchGroup>()

        for (seed in pool) {
            if (!visited.add(seed.stopId)) continue
            val cluster = ArrayList<GtfsStopEntity>()
            val queue = ArrayDeque<GtfsStopEntity>()
            queue.add(seed)

            while (queue.isNotEmpty()) {
                val current = queue.removeFirst()
                cluster.add(current)
                for (candidate in pool) {
                    if (candidate.stopId !in visited && isSiblingStop(current, candidate)) {
                        visited.add(candidate.stopId)
                        queue.add(candidate)
                    }
                }
            }

            val sortedCluster = cluster.sortedBy { it.stopId }
            val primary = sortedCluster.firstOrNull { stop ->
                stop.stopId.equals(trimmed, ignoreCase = true) ||
                    stop.stopCode.equals(trimmed, ignoreCase = true)
            } ?: sortedCluster.first()

            groups.add(StopSearchGroup(primaryStop = primary, stops = sortedCluster))
        }

        return groups
            .sortedWith(
                compareBy<StopSearchGroup>(
                    { groupPriority(it, trimmed, normalizedQuery) },
                    { normalizeStopName(it.displayName) },
                    { it.primaryStop.stopId }
                )
            )
            .take(limit)
    }

    private fun groupPriority(
        group: StopSearchGroup,
        rawQuery: String,
        normalizedQuery: String
    ): Int {
        val exactIdOrCode = group.stops.any { stop ->
            stop.stopId.equals(rawQuery, ignoreCase = true) ||
                stop.stopCode.equals(rawQuery, ignoreCase = true)
        }
        if (exactIdOrCode) return 0

        val normalizedName = normalizeStopName(group.displayName)
        if (normalizedName == normalizedQuery) return 1
        if (normalizedName.startsWith(normalizedQuery)) return 2
        if (normalizedName.contains(normalizedQuery)) return 3
        val tokens = normalizedQuery.split(' ').filter { it.isNotEmpty() }
        if (tokens.isNotEmpty() && tokens.all { normalizedName.contains(it) }) return 4
        return 5
    }

    fun matchesQueryTokens(
        stopName: String,
        normalizedQuery: String,
        precomputedTokens: List<String> = normalizedQuery.split(' ').filter { it.isNotEmpty() }
    ): Boolean {
        val normalizedName = normalizeStopName(stopName)
        if (normalizedName.contains(normalizedQuery)) return true
        return precomputedTokens.isNotEmpty() && precomputedTokens.all { normalizedName.contains(it) }
    }
}
