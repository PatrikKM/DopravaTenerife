package cz.tenerife.doprava

import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.gtfs.GtfsTimeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class GtfsTimeParserTest {

    @Test
    fun parsesStandardAndPostMidnightTimes() {
        assertEquals(8 * 3600 + 30 * 60 + 5, GtfsTimeParser.parseSecondsOrNull("08:30:05"))
        assertEquals(24 * 3600 + 15 * 60, GtfsTimeParser.parseSecondsOrNull("24:15:00"))
        assertEquals(25 * 3600 + 45 * 60, GtfsTimeParser.parseSecondsOrNull("25:45:00"))
        assertNull(GtfsTimeParser.parseSecondsOrNull("invalid"))
        assertNull(GtfsTimeParser.parseSecondsOrNull("12:75:00"))
    }

    @Test
    fun convertsPostMidnightSecondsToNextCalendarDayInCanaryZone() {
        val serviceDate = LocalDate.of(2026, 12, 8)
        val seconds = GtfsTimeParser.parseSecondsOrNull("24:15:00")!!
        val zoned = GtfsTimeParser.toZonedDateTime(
            serviceDate = serviceDate,
            secondsSinceMidnight = seconds,
            zoneId = SystemCanaryClock.CANARY_ZONE_ID
        )

        assertEquals(LocalDate.of(2026, 12, 9), zoned.toLocalDate())
        assertEquals(0, zoned.hour)
        assertEquals(15, zoned.minute)
    }
}
