package cz.tenerife.doprava

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.DynamicTextLocalizer
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.DataSourceMode
import cz.tenerife.doprava.core.model.DelayStatus
import cz.tenerife.doprava.core.model.LineType
import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.location.TenerifeGeoHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class AppI18nTest {

    @Test
    fun `app language parsing and toggle roundtrips properly`() {
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("EN"))
        assertEquals(AppLanguage.CS, AppLanguage.fromCode("cs"))
        assertEquals(AppLanguage.CS, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.EN, AppLanguage.CS.toggled())
        assertEquals(AppLanguage.CS, AppLanguage.EN.toggled())
        assertEquals("Ahoj", tr(AppLanguage.CS, "Ahoj", "Hello"))
        assertEquals("Hello", tr(AppLanguage.EN, "Ahoj", "Hello"))
    }

    @Test
    fun `core badges and intervals translate cleanly between Czech and English`() {
        assertEquals("Živě", DataSourceMode.LIVE_TITSA.localizedLabel(AppLanguage.CS))
        assertEquals("Live", DataSourceMode.LIVE_TITSA.localizedLabel(AppLanguage.EN))
        assertEquals("Simulace", DataSourceMode.SIMULATION.localizedLabel(AppLanguage.CS))
        assertEquals("Simulation", DataSourceMode.SIMULATION.localizedLabel(AppLanguage.EN))

        assertEquals("Včas", DelayStatus.ON_TIME.formatLabel(0, AppLanguage.CS))
        assertEquals("On time", DelayStatus.ON_TIME.formatLabel(0, AppLanguage.EN))
        assertEquals("+4 min", DelayStatus.SLIGHT_DELAY.formatLabel(4, AppLanguage.EN))

        assertEquals("Letištní", LineType.AIRPORT.localizedLabel(AppLanguage.CS))
        assertEquals("Airport", LineType.AIRPORT.localizedLabel(AppLanguage.EN))
        assertEquals("Vypnuto", LiveRefreshInterval.OFF.localizedLabel(AppLanguage.CS))
        assertEquals("Off", LiveRefreshInterval.OFF.localizedLabel(AppLanguage.EN))
    }

    @Test
    fun `clock countdown and geo distance formatting localize punctuation and units`() {
        assertEquals("Nyní", SystemCanaryClock.formatCountdown(0, AppLanguage.CS))
        assertEquals("Now", SystemCanaryClock.formatCountdown(0, AppLanguage.EN))
        assertEquals("za 12 min", SystemCanaryClock.formatCountdown(12, AppLanguage.CS))
        assertEquals("in 12 min", SystemCanaryClock.formatCountdown(12, AppLanguage.EN))
        assertEquals("za 1 h 25 min", SystemCanaryClock.formatCountdown(85, AppLanguage.CS))
        assertEquals("in 1 h 25 min", SystemCanaryClock.formatCountdown(85, AppLanguage.EN))

        assertEquals("1,3 km", TenerifeGeoHelper.formatDistance(1280.0, AppLanguage.CS))
        assertEquals("1.3 km", TenerifeGeoHelper.formatDistance(1280.0, AppLanguage.EN))
    }

    @Test
    fun `dynamic text localizer translates subtitles, bays, day notes, corridors and tags`() {
        assertEquals("Tomorrow", DynamicTextLocalizer.localizeDayNote("Zítra", AppLanguage.EN))
        assertEquals("Stop 14", DynamicTextLocalizer.localizePlatformLabel("Zast. 14", AppLanguage.EN))
        assertEquals("Platform", DynamicTextLocalizer.localizePlatformLabel("Nástupiště", AppLanguage.EN))
        assertEquals("Floor 0", DynamicTextLocalizer.localizePlatformZone("Patro 0", AppLanguage.EN))
        assertEquals("Arrivals", DynamicTextLocalizer.localizePlatformZone("Přílety", AppLanguage.EN))
        assertEquals(
            "TITSA 9181 · Main transfer hub",
            DynamicTextLocalizer.localizeStationSubtitle("TITSA 9181 · Hlavní přestupní uzel", AppLanguage.EN)
        )
        assertEquals(
            "TITSA 1590 9328 · Both directions",
            DynamicTextLocalizer.localizeStationSubtitle("TITSA 1590 9328 · Oba směry", AppLanguage.EN)
        )
        assertEquals(
            "North · TF-5",
            DynamicTextLocalizer.localizeCorridorName("Sever · TF-5", AppLanguage.EN)
        )
        assertEquals(
            "Teide National Park",
            DynamicTextLocalizer.localizeRegionName("Národní park Teide", AppLanguage.EN)
        )
        assertEquals(
            "Low-floor",
            DynamicTextLocalizer.localizeTagOrZone("Nízkopodlažní", AppLanguage.EN)
        )
    }
}
