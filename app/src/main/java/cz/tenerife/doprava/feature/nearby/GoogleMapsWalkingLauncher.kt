package cz.tenerife.doprava.feature.nearby

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import cz.tenerife.doprava.data.location.TenerifeGeoHelper

/**
 * Opens Google Maps walking directions to a Tenerife bus stop using standard ACTION_VIEW URLs
 * without any Google Maps API keys or SDK dependencies.
 */
object GoogleMapsWalkingLauncher {

    private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"

    fun openWalkingDirections(
        context: Context,
        destinationLat: Double,
        destinationLon: Double,
        originLat: Double? = null,
        originLon: Double? = null
    ): Boolean {
        val url = TenerifeGeoHelper.buildGoogleMapsWalkingUri(
            destinationLat = destinationLat,
            destinationLon = destinationLon,
            originLat = originLat,
            originLon = originLon
        )
        val uri = Uri.parse(url)

        val mapsIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(GOOGLE_MAPS_PACKAGE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(mapsIntent)
            return true
        } catch (_: ActivityNotFoundException) {
            // Fall through to generic browser / map chooser.
        } catch (_: SecurityException) {
            // Fall through to generic browser / map chooser.
        }

        val genericIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(genericIntent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
