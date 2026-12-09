package cz.tenerife.doprava

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.model.WalkingMapApp
import cz.tenerife.doprava.data.gtfs.StopGroupingHelper
import cz.tenerife.doprava.data.location.GeoPoint
import cz.tenerife.doprava.data.location.TenerifeGeoHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import kotlin.random.Random

class TenerifeGeoHelperTest {

    @Test
    fun `isOnTenerife accepts Tenerife towns and rejects Czechia and neighboring islands`() {
        assertTrue(TenerifeGeoHelper.isOnTenerife(GeoPoint(28.4596, -16.2507))) // Santa Cruz
        assertTrue(TenerifeGeoHelper.isOnTenerife(GeoPoint(28.5718, -16.3274))) // Punta del Hidalgo
        assertTrue(TenerifeGeoHelper.isOnTenerife(GeoPoint(28.3420, -16.9210))) // Punta de Teno
        assertTrue(TenerifeGeoHelper.isOnTenerife(GeoPoint(28.0539, -16.7155))) // Los Cristianos
        assertTrue(TenerifeGeoHelper.isOnTenerife(GeoPoint(28.2723, -16.6425))) // Teide

        assertFalse(TenerifeGeoHelper.isOnTenerife(GeoPoint(50.0755, 14.4378))) // Prague
        assertFalse(TenerifeGeoHelper.isOnTenerife(GeoPoint(40.4168, -3.7038))) // Madrid
        assertFalse(TenerifeGeoHelper.isOnTenerife(GeoPoint(28.1235, -15.4363))) // Gran Canaria
        assertFalse(TenerifeGeoHelper.isOnTenerife(GeoPoint(28.0916, -17.1133))) // La Gomera
    }

    @Test
    fun `randomPointNear stays inside Tenerife and expected walking radius`() {
        val anchor = GeoPoint(28.4596, -16.2507)
        val rng = Random(42)
        repeat(20) {
            val pt = TenerifeGeoHelper.randomPointNear(anchor, minMeters = 70.0, maxMeters = 360.0, random = rng)
            assertTrue(TenerifeGeoHelper.isOnTenerife(pt))
            val dist = StopGroupingHelper.distanceMeters(
                anchor.latitude,
                anchor.longitude,
                pt.latitude,
                pt.longitude
            )
            assertTrue("Expected distance in 60..380m, got $dist", dist in 60.0..380.0)
        }
    }

    @Test
    fun `buildGoogleMapsWalkingUri uses dot decimals even under Czech locale`() {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale("cs", "CZ"))
            val direct = TenerifeGeoHelper.buildGoogleMapsWalkingUri(
                destinationLat = 28.459612,
                destinationLon = -16.250734
            )
            assertEquals(
                "https://www.google.com/maps/dir/?api=1&destination=28.459612,-16.250734&travelmode=walking",
                direct
            )

            val demoWithOrigin = TenerifeGeoHelper.buildGoogleMapsWalkingUri(
                destinationLat = 28.571800,
                destinationLon = -16.327400,
                originLat = 28.570100,
                originLon = -16.328900
            )
            assertEquals(
                "https://www.google.com/maps/dir/?api=1&origin=28.570100,-16.328900&destination=28.571800,-16.327400&travelmode=walking",
                demoWithOrigin
            )
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun `walking time and distance formatting produce expected strings`() {
        assertEquals(1, TenerifeGeoHelper.estimateWalkingMinutes(30.0))
        assertEquals(3, TenerifeGeoHelper.estimateWalkingMinutes(225.0))
        assertEquals("240 m", TenerifeGeoHelper.formatDistance(240.4))
        assertEquals("1,3 km", TenerifeGeoHelper.formatDistance(1280.0))
    }

    @Test
    fun `buildMapyComWalkingUri uses lon lat order outdoor foot_fast and dot decimals`() {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale("cs", "CZ"))
            val direct = TenerifeGeoHelper.buildMapyComWalkingUri(
                destinationLat = 28.459612,
                destinationLon = -16.250734
            )
            assertEquals(
                "https://mapy.com/fnc/v1/route?mapset=outdoor&end=-16.250734,28.459612&routeType=foot_fast",
                direct
            )

            val withOrigin = TenerifeGeoHelper.buildMapyComWalkingUri(
                destinationLat = 28.571800,
                destinationLon = -16.327400,
                originLat = 28.570100,
                originLon = -16.328900
            )
            assertEquals(
                "https://mapy.com/fnc/v1/route?mapset=outdoor&start=-16.328900,28.570100&end=-16.327400,28.571800&routeType=foot_fast",
                withOrigin
            )
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun `walking map preference enum parses safely and localizes`() {
        assertEquals(WalkingMapApp.GOOGLE_MAPS, WalkingMapApp.fromCode(null))
        assertEquals(WalkingMapApp.MAPY_COM, WalkingMapApp.fromCode("mapy_com"))
        assertEquals("Google Mapy", WalkingMapApp.GOOGLE_MAPS.localizedLabel(AppLanguage.CS))
        assertEquals("Google Maps", WalkingMapApp.GOOGLE_MAPS.localizedLabel(AppLanguage.EN))
        assertEquals("Mapy.com", WalkingMapApp.MAPY_COM.localizedLabel(AppLanguage.CS))
        assertEquals("Mapy.com (Mapy.cz)", WalkingMapApp.MAPY_COM.localizedChipLabel(AppLanguage.EN))
    }
}
