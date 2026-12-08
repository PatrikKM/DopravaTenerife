package cz.tenerife.doprava

import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test

class StationPlatformResolutionTest {

    private val registry = DefaultStationRegistry()
    private val santaCruz = registry.getDefaultStation()

    @Test
    fun prefersGtfsPlatformCodeOverLocalMap() {
        val (code, label) = santaCruz.resolvePlatformForLine(
            gtfsPlatformCode = "19",
            lineNumber = "014",
            fallbackStopCode = "9181"
        )
        assertEquals("19", code)
        assertEquals("Dársena 19", label)
    }

    @Test
    fun fallsBackToPlatformMapAndThenStopCode() {
        val (mappedCode, mappedLabel) = santaCruz.resolvePlatformForLine(
            gtfsPlatformCode = null,
            lineNumber = "14",
            fallbackStopCode = "9181"
        )
        assertEquals("2", mappedCode)
        assertEquals("Dársena 2", mappedLabel)

        val (unknownCode, unknownLabel) = santaCruz.resolvePlatformForLine(
            gtfsPlatformCode = null,
            lineNumber = "999",
            fallbackStopCode = "9181"
        )
        assertEquals("9181", unknownCode)
        assertEquals("Zast. 9181", unknownLabel)
    }
}
