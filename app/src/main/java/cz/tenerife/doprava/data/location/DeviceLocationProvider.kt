package cz.tenerife.doprava.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.util.Consumer
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

sealed interface LocationResult {
    data class Success(
        val point: GeoPoint,
        val accuracyMeters: Float? = null,
        val provider: String = ""
    ) : LocationResult

    data object PermissionDenied : LocationResult
    data object LocationDisabled : LocationResult
    data object Unavailable : LocationResult
}

interface DeviceLocationProvider {
    fun hasLocationPermission(): Boolean
    suspend fun getCurrentLocation(timeoutMs: Long = 7_000L): LocationResult
}

/**
 * Zero-API native Android LocationManager wrapper with quick recent-fix reuse and single-shot fix.
 */
class AndroidDeviceLocationProvider(
    private val context: Context
) : DeviceLocationProvider {

    override fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    @SuppressLint("MissingPermission")
    override suspend fun getCurrentLocation(timeoutMs: Long): LocationResult {
        if (!hasLocationPermission()) {
            return LocationResult.PermissionDenied
        }

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return LocationResult.Unavailable

        val nowMillis = System.currentTimeMillis()
        val bestCached = getBestLastKnownLocation(locationManager)
        if (bestCached != null && (nowMillis - bestCached.time) <= RECENT_FIX_MAX_AGE_MS) {
            return LocationResult.Success(
                point = GeoPoint(bestCached.latitude, bestCached.longitude),
                accuracyMeters = if (bestCached.hasAccuracy()) bestCached.accuracy else null,
                provider = bestCached.provider ?: "cached"
            )
        }

        val activeProvider = selectBestEnabledProvider(locationManager)
        if (activeProvider == null) {
            return if (bestCached != null) {
                LocationResult.Success(
                    point = GeoPoint(bestCached.latitude, bestCached.longitude),
                    accuracyMeters = if (bestCached.hasAccuracy()) bestCached.accuracy else null,
                    provider = bestCached.provider ?: "last_known"
                )
            } else {
                LocationResult.LocationDisabled
            }
        }

        val freshFix = withTimeoutOrNull(timeoutMs) {
            requestSingleLocation(locationManager, activeProvider)
        }
        if (freshFix != null) {
            return LocationResult.Success(
                point = GeoPoint(freshFix.latitude, freshFix.longitude),
                accuracyMeters = if (freshFix.hasAccuracy()) freshFix.accuracy else null,
                provider = freshFix.provider ?: activeProvider
            )
        }

        val fallback = getBestLastKnownLocation(locationManager)
        if (fallback != null) {
            return LocationResult.Success(
                point = GeoPoint(fallback.latitude, fallback.longitude),
                accuracyMeters = if (fallback.hasAccuracy()) fallback.accuracy else null,
                provider = fallback.provider ?: "fallback"
            )
        }

        return LocationResult.Unavailable
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(
        locationManager: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { continuation ->
        val cancellationSignal = CancellationSignal()
        continuation.invokeOnCancellation {
            runCatching { cancellationSignal.cancel() }
        }
        try {
            LocationManagerCompat.getCurrentLocation(
                locationManager,
                provider,
                cancellationSignal,
                ContextCompat.getMainExecutor(context),
                Consumer { location ->
                    if (continuation.isActive) {
                        continuation.resume(location)
                    }
                }
            )
        } catch (_: Throwable) {
            if (continuation.isActive) {
                continuation.resume(null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnownLocation(locationManager: LocationManager): Location? {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }.distinct()

        var best: Location? = null
        for (provider in candidates) {
            val loc = runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
            if (loc != null && isBetterLocation(loc, best)) {
                best = loc
            }
        }
        return best
    }

    private fun selectBestEnabledProvider(locationManager: LocationManager): String? {
        val preferred = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }
        for (provider in preferred) {
            val enabled = runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false)
            if (enabled) return provider
        }
        return null
    }

    private fun isBetterLocation(candidate: Location, currentBest: Location?): Boolean {
        if (currentBest == null) return true
        val timeDelta = candidate.time - currentBest.time
        if (timeDelta > TWO_MINUTES_MS) return true
        if (timeDelta < -TWO_MINUTES_MS) return false
        val accuracyDelta = candidate.accuracy - currentBest.accuracy
        return accuracyDelta < 0f || (timeDelta >= 0L && accuracyDelta <= 50f)
    }

    private companion object {
        const val RECENT_FIX_MAX_AGE_MS = 120_000L
        const val TWO_MINUTES_MS = 120_000L
    }
}
