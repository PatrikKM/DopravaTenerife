package cz.tenerife.doprava.core.model

import java.time.ZonedDateTime

enum class StopRole {
    PRECEDING,
    ORIGIN,
    INTERMEDIATE,
    DESTINATION
}

/**
 * Single stop along a bus trip's route timeline.
 */
data class RouteStop(
    val stopId: String,
    val titsaStopCode: String,
    val name: String,
    val scheduledTime: ZonedDateTime,
    val estimatedTime: ZonedDateTime = scheduledTime,
    val role: StopRole,
    val platform: String? = null,
    val note: String? = null
)
