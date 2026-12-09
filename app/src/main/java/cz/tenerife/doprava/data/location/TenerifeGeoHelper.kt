package cz.tenerife.doprava.data.location

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.data.gtfs.StopGroupingHelper
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Simple WGS-84 geographic coordinate pair.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

/**
 * Geographic bounds and helper calculations scoped to Tenerife island.
 */
object TenerifeGeoHelper {

    const val TENERIFE_MIN_LAT = 27.97
    const val TENERIFE_MAX_LAT = 28.62
    const val TENERIFE_MIN_LON = -16.96
    const val TENERIFE_MAX_LON = -16.08

    val TENERIFE_CENTER = GeoPoint(latitude = 28.2916, longitude = -16.6291)

    private const val METERS_PER_LAT_DEGREE = 111_320.0
    private const val WALKING_SPEED_METERS_PER_MIN = 75.0

    fun isOnTenerife(point: GeoPoint): Boolean {
        return point.latitude in TENERIFE_MIN_LAT..TENERIFE_MAX_LAT &&
            point.longitude in TENERIFE_MIN_LON..TENERIFE_MAX_LON
    }

    fun distanceToTenerifeKm(point: GeoPoint): Int {
        val meters = StopGroupingHelper.distanceMeters(
            point.latitude,
            point.longitude,
            TENERIFE_CENTER.latitude,
            TENERIFE_CENTER.longitude
        )
        return (meters / 1000.0).roundToInt().coerceAtLeast(1)
    }

    fun estimateWalkingMinutes(distanceMeters: Double): Int {
        return (distanceMeters / WALKING_SPEED_METERS_PER_MIN)
            .roundToInt()
            .coerceAtLeast(1)
    }

    fun formatDistance(
        distanceMeters: Double,
        lang: AppLanguage = AppLanguage.CS
    ): String {
        return if (distanceMeters < 1000.0) {
            "${distanceMeters.roundToInt()} m"
        } else {
            val km = distanceMeters / 1000.0
            val formatted = String.format(Locale.US, "%.1f km", km)
            if (lang == AppLanguage.CS) formatted.replace('.', ',') else formatted
        }
    }

    fun offsetPoint(
        origin: GeoPoint,
        distanceMeters: Double,
        bearingDegrees: Double
    ): GeoPoint {
        val bearingRad = Math.toRadians(bearingDegrees)
        val northMeters = distanceMeters * cos(bearingRad)
        val eastMeters = distanceMeters * sin(bearingRad)

        val dLat = northMeters / METERS_PER_LAT_DEGREE
        val cosLat = cos(Math.toRadians(origin.latitude)).coerceAtLeast(0.5)
        val dLon = eastMeters / (METERS_PER_LAT_DEGREE * cosLat)

        return GeoPoint(
            latitude = (origin.latitude + dLat).coerceIn(TENERIFE_MIN_LAT, TENERIFE_MAX_LAT),
            longitude = (origin.longitude + dLon).coerceIn(TENERIFE_MIN_LON, TENERIFE_MAX_LON)
        )
    }

    fun randomPointNear(
        anchor: GeoPoint,
        minMeters: Double = 70.0,
        maxMeters: Double = 360.0,
        random: Random = Random.Default
    ): GeoPoint {
        val safeMax = maxOf(maxMeters, minMeters + 1.0)
        val distance = minMeters + random.nextDouble() * (safeMax - minMeters)
        val bearing = random.nextDouble() * 360.0
        return offsetPoint(anchor, distanceMeters = distance, bearingDegrees = bearing)
    }

    fun buildGoogleMapsWalkingUri(
        destinationLat: Double,
        destinationLon: Double,
        originLat: Double? = null,
        originLon: Double? = null
    ): String {
        val dLat = String.format(Locale.US, "%.6f", destinationLat)
        val dLon = String.format(Locale.US, "%.6f", destinationLon)
        return if (originLat != null && originLon != null) {
            val oLat = String.format(Locale.US, "%.6f", originLat)
            val oLon = String.format(Locale.US, "%.6f", originLon)
            "https://www.google.com/maps/dir/?api=1&origin=$oLat,$oLon&destination=$dLat,$dLon&travelmode=walking"
        } else {
            "https://www.google.com/maps/dir/?api=1&destination=$dLat,$dLon&travelmode=walking"
        }
    }

    fun buildMapyComWalkingUri(
        destinationLat: Double,
        destinationLon: Double,
        originLat: Double? = null,
        originLon: Double? = null
    ): String {
        val dLon = String.format(Locale.US, "%.6f", destinationLon)
        val dLat = String.format(Locale.US, "%.6f", destinationLat)
        return if (originLat != null && originLon != null) {
            val oLon = String.format(Locale.US, "%.6f", originLon)
            val oLat = String.format(Locale.US, "%.6f", originLat)
            "https://mapy.com/fnc/v1/route?mapset=outdoor&start=$oLon,$oLat&end=$dLon,$dLat&routeType=foot_fast"
        } else {
            "https://mapy.com/fnc/v1/route?mapset=outdoor&end=$dLon,$dLat&routeType=foot_fast"
        }
    }
}
