package cz.tenerife.doprava

import cz.tenerife.doprava.data.gtfs.GtfsCalendarEvaluator
import cz.tenerife.doprava.data.local.gtfs.GtfsCalendarDateEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsCalendarEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class GtfsCalendarEvaluatorTest {

    @Test
    fun evaluatesCalendarAndCalendarDatesExceptions() {
        val tuesday = LocalDate.of(2026, 12, 8)
        val calendars = listOf(
            GtfsCalendarEntity(
                serviceId = "WEEKDAY",
                monday = true,
                tuesday = true,
                wednesday = true,
                thursday = true,
                friday = true,
                saturday = false,
                sunday = false,
                startDate = "20261201",
                endDate = "20261231"
            ),
            GtfsCalendarEntity(
                serviceId = "SUNDAY_ONLY",
                monday = false,
                tuesday = false,
                wednesday = false,
                thursday = false,
                friday = false,
                saturday = false,
                sunday = true,
                startDate = "20261201",
                endDate = "20261231"
            )
        )
        val exceptions = listOf(
            GtfsCalendarDateEntity("WEEKDAY", "20261208", exceptionType = 2),
            GtfsCalendarDateEntity("HOLIDAY_SPECIAL", "20261208", exceptionType = 1)
        )

        val active = GtfsCalendarEvaluator.activeServiceIds(tuesday, calendars, exceptions)
        assertEquals(setOf("HOLIDAY_SPECIAL"), active)
    }
}
