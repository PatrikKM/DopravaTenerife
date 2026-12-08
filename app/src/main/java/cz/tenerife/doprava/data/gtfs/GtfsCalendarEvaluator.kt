package cz.tenerife.doprava.data.gtfs

import cz.tenerife.doprava.data.local.gtfs.GtfsCalendarDateEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsCalendarEntity
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Evaluates active GTFS service IDs for a given date combining `calendar.txt`
 * weekday schedules and `calendar_dates.txt` exception overrides (TITSA primarily
 * drives active service dates via `calendar_dates.txt`).
 */
object GtfsCalendarEvaluator {

    private const val EXCEPTION_ADDED = 1
    private const val EXCEPTION_REMOVED = 2

    fun activeServiceIds(
        date: LocalDate,
        calendars: List<GtfsCalendarEntity>,
        calendarDates: List<GtfsCalendarDateEntity>
    ): Set<String> {
        val dateStr = GtfsTimeParser.formatGtfsDate(date)
        val dayOfWeek = date.dayOfWeek
        val active = HashSet<String>(calendars.size + calendarDates.size)

        for (calendar in calendars) {
            if (dateStr >= calendar.startDate &&
                dateStr <= calendar.endDate &&
                isDayEnabled(calendar, dayOfWeek)
            ) {
                active.add(calendar.serviceId)
            }
        }

        for (exception in calendarDates) {
            if (exception.date != dateStr) continue
            when (exception.exceptionType) {
                EXCEPTION_ADDED -> active.add(exception.serviceId)
                EXCEPTION_REMOVED -> active.remove(exception.serviceId)
            }
        }

        return active
    }

    private fun isDayEnabled(calendar: GtfsCalendarEntity, dayOfWeek: DayOfWeek): Boolean {
        return when (dayOfWeek) {
            DayOfWeek.MONDAY -> calendar.monday
            DayOfWeek.TUESDAY -> calendar.tuesday
            DayOfWeek.WEDNESDAY -> calendar.wednesday
            DayOfWeek.THURSDAY -> calendar.thursday
            DayOfWeek.FRIDAY -> calendar.friday
            DayOfWeek.SATURDAY -> calendar.saturday
            DayOfWeek.SUNDAY -> calendar.sunday
        }
    }
}
