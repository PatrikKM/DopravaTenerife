package cz.tenerife.doprava.core.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Supported application UI languages with instant toggle and DataStore persistence.
 */
enum class AppLanguage(val code: String) {
    CS("cs"),
    EN("en");

    fun toggled(): AppLanguage = when (this) {
        CS -> EN
        EN -> CS
    }

    companion object {
        fun fromCode(code: String?): AppLanguage {
            return when (code?.trim()?.lowercase()) {
                "en" -> EN
                else -> CS
            }
        }
    }
}

/**
 * Process-wide active language mirror for non-Compose formatters, ViewModels, and repositories.
 */
object AppLanguageState {
    @Volatile
    var current: AppLanguage = AppLanguage.CS
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.CS }
val LocalToggleAppLanguage = staticCompositionLocalOf<() -> Unit> { {} }
val LocalSetAppLanguage = staticCompositionLocalOf<(AppLanguage) -> Unit> { {} }

@Composable
@ReadOnlyComposable
fun tr(cs: String, en: String): String {
    return if (LocalAppLanguage.current == AppLanguage.EN) en else cs
}

fun tr(lang: AppLanguage, cs: String, en: String): String {
    return if (lang == AppLanguage.EN) en else cs
}

/**
 * Translates persisted/dynamic Czech metadata labels into the active [AppLanguage]
 * while preserving authentic Spanish Tenerife place and stop names.
 */
object DynamicTextLocalizer {

    fun localizeDayNote(note: String?, lang: AppLanguage): String? {
        if (note == null || lang == AppLanguage.CS) return note
        return when (note.trim()) {
            "Zítra" -> "Tomorrow"
            else -> note
        }
    }

    fun localizePlatformLabel(label: String, lang: AppLanguage): String {
        if (lang == AppLanguage.CS) return label
        val trimmed = label.trim()
        return when {
            trimmed == "Nástupiště" -> "Platform"
            trimmed.startsWith("Zast. ") -> "Stop ${trimmed.removePrefix("Zast. ")}"
            else -> label
        }
    }

    fun localizePlatformZone(zone: String?, lang: AppLanguage): String? {
        if (zone == null || lang == AppLanguage.CS) return zone
        return when (zone.trim()) {
            "Terminál" -> "Terminal"
            "Patro 0" -> "Floor 0"
            "Patro 1" -> "Floor 1"
            "Patro 2" -> "Floor 2"
            "Přílety" -> "Arrivals"
            else -> zone
        }
    }

    fun localizeStationCity(city: String, lang: AppLanguage): String {
        if (lang == AppLanguage.CS) return city
        return when (city.trim()) {
            "Vlastní zastávka" -> "Custom stop"
            "Vyhledaná zastávka" -> "Searched stop"
            "Nejbližší zastávka" -> "Nearest stop"
            "Plánovač trasy" -> "Route planner"
            else -> city
        }
    }

    fun localizeStationSubtitle(subtitle: String?, lang: AppLanguage): String? {
        if (subtitle == null || lang == AppLanguage.CS) return subtitle
        return subtitle
            .replace("Hlavní přestupní uzel", "Main transfer hub")
            .replace("Severní pobřeží", "North coast")
            .replace("Severní a univerzitní uzel", "North & university hub")
            .replace("Jižní přestupní terminál", "South transfer terminal")
            .replace("Jižní pobřeží · automatické GTFS párování", "South coast · auto GTFS matching")
            .replace("Jižní pobřeží", "South coast")
            .replace("Jižní letiště", "South airport")
            .replace("Severní letiště · Los Rodeos", "North airport · Los Rodeos")
            .replace("Oba směry", "Both directions")
            .replace("Přidaná zastávka", "Added stop")
            .replace("Vyhledaná zastávka", "Searched stop")
            .replace("Nejbližší zastávka", "Nearest stop")
            .replace("Plánovač trasy", "Route planner")
            .replace("Zastávka ", "Stop ")
    }

    fun localizeCorridorName(name: String, lang: AppLanguage): String {
        if (lang == AppLanguage.CS) return name
        return when (name.trim()) {
            "Metropolitní (autobusy)" -> "Metropolitan (buses)"
            "Bajamar · Punta del Hidalgo" -> "Bajamar · Punta del Hidalgo"
            "Anaga · Severovýchod" -> "Anaga · Northeast"
            "Sever · TF-5" -> "North · TF-5"
            "Jih · TF-1" -> "South · TF-1"
            "Západ · Teno" -> "West · Teno"
            "Teide · Horské linky" -> "Teide · Mountain routes"
            "El Médano · Jižní pobřeží" -> "El Médano · South coast"
            else -> name
        }
    }

    fun localizeRegionName(region: String, lang: AppLanguage): String {
        if (lang == AppLanguage.CS) return region
        return when (region.trim()) {
            "Metropolitní" -> "Metropolitan"
            "Severovýchod · Pobřeží" -> "Northeast · Coast"
            "Severovýchod · Anaga" -> "Northeast · Anaga"
            "Sever" -> "North"
            "Severozápad" -> "Northwest"
            "Národní park Teide" -> "Teide National Park"
            "Jižní svahy" -> "South slopes"
            "Masiv Teno" -> "Teno Massif"
            "Západ" -> "West"
            "Západní pobřeží" -> "West coast"
            "Východ" -> "East"
            "Jih" -> "South"
            "Jižní pobřeží" -> "South coast"
            "Pobřeží" -> "Coast"
            else -> region
        }
    }

    fun localizeTagOrZone(text: String, lang: AppLanguage): String {
        if (lang == AppLanguage.CS) return text
        return when (text.trim()) {
            "Zóna Metropolitana" -> "Metropolitan Zone"
            "Zóna Santa Cruz" -> "Santa Cruz Zone"
            "Severní Tenerife" -> "North Tenerife"
            "Jižní Tenerife" -> "South Tenerife"
            "Metropolitní" -> "Metropolitan"
            "Nízkopodlažní" -> "Low-floor"
            "Pobřežní trasa" -> "Coastal route"
            "Bezbariérový" -> "Wheelchair accessible"
            "Přes TF-5" -> "Via TF-5"
            "Wi-Fi na palubě" -> "On-board Wi-Fi"
            "Dálnice TF-1" -> "TF-1 Motorway"
            "Městská" -> "Urban"
            "Přímý spoj po dálnici TF-5 bez mezizastávek" ->
                "Direct TF-5 motorway service without intermediate stops"
            "Zahuštěný provoz na dálnici TF-1 u Güímaru" ->
                "Heavy traffic on TF-1 motorway near Güímar"
            else -> text
        }
    }
}
