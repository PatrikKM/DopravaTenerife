package cz.tenerife.doprava.feature.nearby

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import cz.tenerife.doprava.core.model.WalkingMapApp
import cz.tenerife.doprava.data.location.TenerifeGeoHelper

/**
 * Opens walking directions to a Tenerife bus stop using either Google Maps or Mapy.com (Mapy.cz)
 * via standard ACTION_VIEW URLs without any paid API keys or SDK dependencies.
 */
object GoogleMapsWalkingLauncher {

    private const val GOOGLE_MAPS_PACKAGE = "com.google.android.apps.maps"
    private const val MAPY_COM_PACKAGE = "cz.seznam.mapy"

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
        return launchWithPreferredPackage(context, url, GOOGLE_MAPS_PACKAGE)
    }

    fun openMapyComWalkingDirections(
        context: Context,
        destinationLat: Double,
        destinationLon: Double,
        originLat: Double? = null,
        originLon: Double? = null
    ): Boolean {
        val url = TenerifeGeoHelper.buildMapyComWalkingUri(
            destinationLat = destinationLat,
            destinationLon = destinationLon,
            originLat = originLat,
            originLon = originLon
        )
        return launchWithPreferredPackage(context, url, MAPY_COM_PACKAGE)
    }

    fun openWalkingDirectionsForApp(
        context: Context,
        app: WalkingMapApp,
        destinationLat: Double,
        destinationLon: Double,
        originLat: Double? = null,
        originLon: Double? = null
    ): Boolean {
        return when (app) {
            WalkingMapApp.GOOGLE_MAPS -> openWalkingDirections(
                context = context,
                destinationLat = destinationLat,
                destinationLon = destinationLon,
                originLat = originLat,
                originLon = originLon
            )

            WalkingMapApp.MAPY_COM -> openMapyComWalkingDirections(
                context = context,
                destinationLat = destinationLat,
                destinationLon = destinationLon,
                originLat = originLat,
                originLon = originLon
            )
        }
    }

    private fun launchWithPreferredPackage(
        context: Context,
        url: String,
        preferredPackage: String
    ): Boolean {
        val uri = Uri.parse(url)
        val appIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(preferredPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(appIntent)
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
