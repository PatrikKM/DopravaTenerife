package cz.tenerife.doprava.core.model

/**
 * Extensible badge/tag classification attached to a departure or trip.
 * Allows future phases to add accessibility, tariff zone, service type, or operator alerts
 * without altering the board or detail layout structure.
 */
enum class TagCategory {
    SERVICE_TYPE,
    ACCESSIBILITY,
    TARIFF_ZONE,
    OPERATOR_NOTE,
    CUSTOM
}

data class DepartureTag(
    val id: String,
    val label: String,
    val category: TagCategory = TagCategory.CUSTOM
)
