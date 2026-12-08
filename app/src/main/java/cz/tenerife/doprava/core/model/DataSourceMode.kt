package cz.tenerife.doprava.core.model

/**
 * Identifies the active source powering the departure board.
 */
enum class DataSourceMode(val displayLabel: String) {
    SIMULATION("Simulace"),
    OFFLINE_GTFS("Offline GTFS"),
    LIVE_TITSA("Živě"),
    HYBRID("Živě")
}
