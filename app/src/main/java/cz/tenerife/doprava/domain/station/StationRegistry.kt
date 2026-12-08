package cz.tenerife.doprava.domain.station

import cz.tenerife.doprava.core.model.PlatformInfo
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.util.concurrent.ConcurrentHashMap

/**
 * Central extensible registry of Tenerife bus stations / interchanges.
 * UI layers read stations solely from this registry without hardcoding cities or names.
 */
interface StationRegistry {
    fun getStations(): List<StationConfig>
    fun observeStations(): Flow<List<StationConfig>> = flowOf(getStations())
    fun getDefaultStation(): StationConfig
    fun getStationById(stationId: String): StationConfig?
    fun registerAdHocStation(station: StationConfig) {}
}

class DefaultStationRegistry : StationRegistry {

    private val adHocStations = ConcurrentHashMap<String, StationConfig>()

    private val stations: List<StationConfig> = listOf(
        StationConfig(
            id = SANTA_CRUZ_ID,
            city = "Santa Cruz de Tenerife",
            stationName = "Intercambiador Sta. Cruz",
            titsaStopIds = listOf("9181"),
            subtitle = "TITSA 9181 · Hlavní přestupní uzel",
            gtfsNameKeywords = listOf("INTERCAMBIADOR STA. CRUZ", "INTERCAMBIADOR SANTA CRUZ"),
            platforms = mapOf(
                "1" to PlatformInfo("1", "Dársena 1", "Planta 0", "Metropolitní linky"),
                "2" to PlatformInfo("2", "Dársena 2", "Planta 0", "Směr La Laguna (metropolitní)"),
                "3" to PlatformInfo("3", "Dársena 3", "Planta 0", "Směr La Laguna / Tacoronte"),
                "5" to PlatformInfo("5", "Dársena 5", "Planta 0", "Směr La Laguna – Express"),
                "10" to PlatformInfo("10", "Dársena 10", "Planta 1", "Severní a letištní linky"),
                "14" to PlatformInfo("14", "Dársena 14", "Planta 1", "Severní linky (TF-5)"),
                "16" to PlatformInfo("16", "Dársena 16", "Planta 1", "Směr Candelaria / Güímar"),
                "20" to PlatformInfo("20", "Dársena 20", "Planta 1", "Jižní expresní linky (TF-1)"),
                "22" to PlatformInfo("22", "Dársena 22", "Planta 1", "Jižní linky a letiště (TF-1)"),
                "24" to PlatformInfo("24", "Dársena 24", "Planta 2", "Městské linky – Centrum"),
                "26" to PlatformInfo("26", "Dársena 26", "Planta 2", "Městské linky – Ofra / Hospital"),
                "29" to PlatformInfo("29", "Dársena 29", "Planta 2", "Městské linky – Añaza / Barranco Grande"),
                "31" to PlatformInfo("31", "Dársena 31", "Planta 2", "Pobřežní linky – San Andrés / Teresitas"),
                "34" to PlatformInfo("34", "Dársena 34", "Planta 2", "Městské linky – Ramblas / Somosierra")
            ),
            platformMap = mapOf(
                "014" to "2",
                "015" to "3",
                "020" to "5",
                "026" to "1",
                "102" to "14",
                "103" to "14",
                "108" to "14",
                "110" to "22",
                "111" to "22",
                "120" to "16",
                "122" to "16",
                "905" to "26",
                "908" to "26",
                "910" to "31",
                "914" to "24",
                "920" to "34",
                "921" to "34",
                "934" to "29",
                "936" to "29"
            )
        ),
        StationConfig(
            id = PUERTO_DE_LA_CRUZ_ID,
            city = "Puerto de la Cruz",
            stationName = "Estación Puerto de la Cruz",
            titsaStopIds = listOf("5090"),
            subtitle = "TITSA 5090 · Severní pobřeží",
            gtfsNameKeywords = listOf("ESTACION PUERTO DE LA CRUZ", "PUERTO DE LA CRUZ"),
            platforms = mapOf(
                "1" to PlatformInfo("1", "Dársena 1", "Terminál", "Směr Santa Cruz / TF-5"),
                "4" to PlatformInfo("4", "Dársena 4", "Terminál", "Směr La Orotava / Icod")
            ),
            platformMap = mapOf(
                "102" to "1",
                "103" to "1",
                "352" to "4",
                "363" to "4"
            )
        ),
        StationConfig(
            id = LA_LAGUNA_ID,
            city = "San Cristóbal de La Laguna",
            stationName = "Intercambiador La Laguna",
            titsaStopIds = listOf("2625"),
            subtitle = "TITSA 2625 · Severní a univerzitní uzel",
            gtfsNameKeywords = listOf("INTERCAMBIADOR LA LAGUNA", "LA LAGUNA"),
            platforms = mapOf(
                "1" to PlatformInfo("1", "Dársena 1", "Patro 0", "Směr Santa Cruz"),
                "2" to PlatformInfo("2", "Dársena 2", "Patro 0", "Směr Santa Cruz – Express"),
                "4" to PlatformInfo("4", "Dársena 4", "Patro 0", "Směr Tacoronte / Icod"),
                "8" to PlatformInfo("8", "Dársena 8", "Patro 1", "Směr Letiště TFN / Anaga")
            ),
            platformMap = mapOf(
                "014" to "1",
                "015" to "1",
                "020" to "2",
                "102" to "4"
            )
        ),
        StationConfig(
            id = COSTA_ADEJE_ID,
            city = "Costa Adeje",
            stationName = "Estación Costa Adeje",
            titsaStopIds = listOf("7164"),
            subtitle = "TITSA 7164 · Jižní přestupní terminál",
            gtfsNameKeywords = listOf("ESTACION COSTA ADEJE", "COSTA ADEJE"),
            platforms = mapOf(
                "3" to PlatformInfo("3", "Dársena 3", "Terminál", "Směr Los Cristianos / TF-1"),
                "6" to PlatformInfo("6", "Dársena 6", "Terminál", "Směr Playa de Las Américas"),
                "10" to PlatformInfo("10", "Dársena 10", "Terminál", "Směr Santa Cruz – Express")
            ),
            platformMap = mapOf(
                "110" to "10",
                "111" to "10",
                "467" to "3"
            )
        ),
        StationConfig(
            id = LOS_CRISTIANOS_ID,
            city = "Los Cristianos",
            stationName = "Los Cristianos",
            titsaStopIds = emptyList(),
            subtitle = "Jižní pobřeží · automatické GTFS párování",
            gtfsNameKeywords = listOf("LOS CRISTIANOS"),
            platforms = mapOf(
                "1" to PlatformInfo("1", "Dársena 1", "Terminál", "Směr Costa Adeje / Las Américas"),
                "2" to PlatformInfo("2", "Dársena 2", "Terminál", "Směr Letiště TFS / Santa Cruz")
            ),
            platformMap = mapOf(
                "110" to "2",
                "111" to "2",
                "467" to "1"
            )
        ),
        StationConfig(
            id = AEROPUERTO_SUR_ID,
            city = "Aeropuerto Tenerife Sur",
            stationName = "Aeropuerto Tenerife Sur (TFS)",
            titsaStopIds = listOf("7571"),
            subtitle = "TITSA 7571 · Jižní letiště",
            gtfsNameKeywords = listOf("AEROPUERTO SUR", "REINA SOFIA", "TENERIFE SUR"),
            platforms = mapOf(
                "1" to PlatformInfo("1", "Dársena 1", "Přílety", "Směr Santa Cruz / Costa Adeje")
            ),
            platformMap = mapOf(
                "040" to "1",
                "111" to "1",
                "711" to "1"
            )
        ),
        StationConfig(
            id = AEROPUERTO_NORTE_ID,
            city = "Aeropuerto Tenerife Norte",
            stationName = "Aeropuerto Tenerife Norte (TFN)",
            titsaStopIds = emptyList(),
            subtitle = "Severní letiště · Los Rodeos",
            gtfsNameKeywords = listOf("AEROPUERTO NORTE", "LOS RODEOS", "TENERIFE NORTE"),
            platforms = mapOf(
                "1" to PlatformInfo("1", "Dársena 1", "Terminál", "Směr Santa Cruz / Puerto de la Cruz")
            ),
            platformMap = mapOf(
                "020" to "1",
                "030" to "1",
                "102" to "1"
            )
        )
    )

    override fun getStations(): List<StationConfig> = stations

    override fun getDefaultStation(): StationConfig = stations.first()

    override fun getStationById(stationId: String): StationConfig? =
        stations.firstOrNull { it.id == stationId } ?: adHocStations[stationId]

    override fun registerAdHocStation(station: StationConfig) {
        adHocStations[station.id] = station
    }

    companion object {
        const val SANTA_CRUZ_ID = "santa_cruz_intercambiador"
        const val PUERTO_DE_LA_CRUZ_ID = "puerto_de_la_cruz"
        const val LA_LAGUNA_ID = "la_laguna_intercambiador"
        const val COSTA_ADEJE_ID = "costa_adeje_estacion"
        const val LOS_CRISTIANOS_ID = "los_cristianos"
        const val AEROPUERTO_SUR_ID = "aeropuerto_tenerife_sur"
        const val AEROPUERTO_NORTE_ID = "aeropuerto_tenerife_norte"
    }
}

/**
 * Combines built-in Tenerife hubs with user-added custom stations persisted in DataStore.
 */
class DynamicStationRegistry(
    private val builtInRegistry: StationRegistry,
    userPreferencesRepository: UserPreferencesRepository,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) : StationRegistry {

    private val adHocStations = MutableStateFlow<Map<String, StationConfig>>(emptyMap())

    private val combinedStations: StateFlow<List<StationConfig>> =
        userPreferencesRepository.settingsFlow
            .map { settings ->
                val builtIn = builtInRegistry.getStations()
                val custom = settings.customStations.filter { customStation ->
                    builtIn.none { it.id == customStation.id }
                }
                builtIn + custom
            }
            .stateIn(
                scope = scope,
                started = SharingStarted.Eagerly,
                initialValue = builtInRegistry.getStations()
            )

    override fun getStations(): List<StationConfig> = combinedStations.value

    override fun observeStations(): Flow<List<StationConfig>> = combinedStations

    override fun getDefaultStation(): StationConfig = builtInRegistry.getDefaultStation()

    override fun getStationById(stationId: String): StationConfig? =
        combinedStations.value.firstOrNull { it.id == stationId } ?: adHocStations.value[stationId]

    override fun registerAdHocStation(station: StationConfig) {
        adHocStations.update { current -> current + (station.id to station) }
    }
}
