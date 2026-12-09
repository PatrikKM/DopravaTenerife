package cz.tenerife.doprava.core.model

import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.tr

/**
 * Identifies the active source powering the departure board.
 */
enum class DataSourceMode(val displayLabel: String) {
    SIMULATION("Simulace"),
    OFFLINE_GTFS("Offline GTFS"),
    LIVE_TITSA("Živě"),
    HYBRID("Živě");

    fun localizedLabel(lang: AppLanguage = AppLanguage.CS): String = when (this) {
        SIMULATION -> tr(lang, "Simulace", "Simulation")
        OFFLINE_GTFS -> "Offline GTFS"
        LIVE_TITSA, HYBRID -> tr(lang, "Živě", "Live")
    }
}
