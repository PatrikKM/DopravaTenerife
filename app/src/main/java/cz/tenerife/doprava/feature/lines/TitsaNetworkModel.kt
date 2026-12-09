package cz.tenerife.doprava.feature.lines

import java.text.Normalizer

/**
 * Bus-only trunk corridor on the Tenerife island diagram (strictly excluding trams).
 */
data class BusCorridor(
    val id: String,
    val name: String,
    val colorHex: Long,
    val summaryLines: List<String>
)

/**
 * Schematic geographic node on the Tenerife bus network map.
 * [x] and [y] are normalized diagram coordinates in `0f..1f`.
 * [isTransferHub] distinguishes major transfer points (marked with `T`) from regular stops.
 */
data class NetworkNode(
    val id: String,
    val name: String,
    val shortLabel: String,
    val x: Float,
    val y: Float,
    val isTransferHub: Boolean,
    val region: String,
    val lines: List<String>
)

/**
 * Directed/undirected schematic connection between two [NetworkNode]s along a [BusCorridor].
 */
data class NetworkEdge(
    val fromId: String,
    val toId: String,
    val corridorId: String
)

/**
 * Bus route item shown in the TITSA lines list and linked to its representative stop sequence.
 */
data class BusRouteSummary(
    val routeId: String,
    val shortName: String,
    val longName: String,
    val colorHex: Long,
    val fromGtfs: Boolean
)

/**
 * Individual stop along a selected bus route diagram, distinguishing transfer hubs (`T`)
 * from intermediate stops and optionally carrying WGS-84 coordinates from GTFS `stops.txt`.
 */
data class RouteDiagramStop(
    val stopId: String,
    val stopCode: String,
    val name: String,
    val isTransferHub: Boolean,
    val platformCode: String?,
    val sequence: Int,
    val latitude: Double? = null,
    val longitude: Double? = null
)

/**
 * Filters out trams/light rail so only TITSA bus lines and stops appear in the diagram,
 * and identifies official transfer points (`(T)`, Intercambiadores, Estaciones, Aeropuertos).
 */
object TitsaBusLineFilter {

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val TRAM_KEYWORDS = listOf("TRANVIA", "TRAM", "METRO", "METROTENERIFE")
    private val TRAM_CODES = setOf("T1", "T2", "L1", "L2")
    private val LEADING_NUMBER_REGEX = Regex("""^(\d+)""")

    fun isBusRoute(
        routeType: Int,
        shortName: String,
        longName: String
    ): Boolean {
        if (routeType != 3) return false
        val cleanShort = normalizeText(shortName)
        val cleanLong = normalizeText(longName)
        if (cleanShort in TRAM_CODES) return false
        val combined = "$cleanShort $cleanLong"
        if (TRAM_KEYWORDS.any { keyword -> combined.contains(keyword) }) return false
        return true
    }

    fun isTransferStopName(stopName: String): Boolean {
        val normalized = normalizeText(stopName)
        if (normalized.isEmpty()) return false
        return normalized.contains("(T)") ||
            normalized.contains("INTERCAMBIADOR") ||
            normalized.contains("ESTACION") ||
            normalized.contains("AEROPUERTO")
    }

    fun matchesAllQueryTokens(target: String, query: String): Boolean {
        val normalizedTarget = normalizeText(target)
        val normalizedQuery = normalizeText(query)
        if (normalizedQuery.isEmpty()) return true
        if (normalizedTarget.contains(normalizedQuery)) return true
        val tokens = normalizedQuery.split(' ').filter { it.isNotEmpty() }
        return tokens.isNotEmpty() && tokens.all { token -> normalizedTarget.contains(token) }
    }

    fun naturalRouteSortKey(shortName: String): Pair<Int, String> {
        val trimmed = shortName.trim()
        val num = LEADING_NUMBER_REGEX.find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
            ?: Int.MAX_VALUE
        return num to trimmed.uppercase()
    }

    fun normalizeLineKey(lineNumber: String): String {
        val cleaned = lineNumber.trim().uppercase()
        return cleaned.trimStart('0').ifEmpty { cleaned }
    }

    fun normalizeText(input: String): String {
        val decomposed = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
        val stripped = DIACRITICS_REGEX.replace(decomposed, "")
        return WHITESPACE_REGEX.replace(stripped.uppercase(), " ").trim()
    }
}

/**
 * Declarative bus-only network topology across Tenerife, separating major `(T)` transfer hubs
 * from regular coastal, mountain, and village stops. Contains zero trams.
 */
object TitsaIslandNetworkData {

    val islandOutlinePoints: List<Pair<Float, Float>> = listOf(
        0.92f to 0.14f,
        0.96f to 0.22f,
        0.84f to 0.34f,
        0.72f to 0.45f,
        0.70f to 0.57f,
        0.66f to 0.72f,
        0.58f to 0.85f,
        0.44f to 0.94f,
        0.30f to 0.90f,
        0.19f to 0.81f,
        0.12f to 0.67f,
        0.07f to 0.56f,
        0.11f to 0.47f,
        0.24f to 0.43f,
        0.38f to 0.37f,
        0.52f to 0.29f,
        0.63f to 0.21f,
        0.71f to 0.11f,
        0.81f to 0.14f
    )

    /**
     * Approximate WGS-84 `(latitude, longitude)` coastline outline of Tenerife used as background
     * context when rendering full-screen real-GPS bus line maps.
     */
    val tenerifeGeoCoastline: List<Pair<Double, Double>> = listOf(
        28.575 to -16.120,
        28.545 to -16.140,
        28.495 to -16.190,
        28.460 to -16.248,
        28.420 to -16.290,
        28.353 to -16.365,
        28.285 to -16.385,
        28.210 to -16.410,
        28.140 to -16.445,
        28.070 to -16.495,
        28.032 to -16.540,
        28.012 to -16.615,
        28.005 to -16.670,
        28.050 to -16.725,
        28.090 to -16.745,
        28.165 to -16.785,
        28.245 to -16.845,
        28.315 to -16.890,
        28.342 to -16.922,
        28.374 to -16.860,
        28.376 to -16.765,
        28.385 to -16.680,
        28.400 to -16.615,
        28.419 to -16.550,
        28.445 to -16.480,
        28.485 to -16.415,
        28.535 to -16.370,
        28.576 to -16.322,
        28.570 to -16.265,
        28.565 to -16.210
    )

    val corridors: List<BusCorridor> = listOf(
        BusCorridor(
            id = "metro",
            name = "Metropolitní (autobusy)",
            colorHex = 0xFF22C55E,
            summaryLines = listOf("014", "015", "020", "026")
        ),
        BusCorridor(
            id = "northeast_coast",
            name = "Bajamar · Punta del Hidalgo",
            colorHex = 0xFF06B6D4,
            summaryLines = listOf("050", "051", "057", "105")
        ),
        BusCorridor(
            id = "anaga",
            name = "Anaga · Severovýchod",
            colorHex = 0xFFF87171,
            summaryLines = listOf("076", "077", "910", "945", "946", "947")
        ),
        BusCorridor(
            id = "north",
            name = "Sever · TF-5",
            colorHex = 0xFF38BDF8,
            summaryLines = listOf("102", "103", "108", "325", "363")
        ),
        BusCorridor(
            id = "south",
            name = "Jih · TF-1",
            colorHex = 0xFFF59E0B,
            summaryLines = listOf("110", "111", "112", "120", "40", "711")
        ),
        BusCorridor(
            id = "west",
            name = "Západ · Teno",
            colorHex = 0xFF2DD4BF,
            summaryLines = listOf("325", "355", "460", "462", "473", "477")
        ),
        BusCorridor(
            id = "teide",
            name = "Teide · Hory",
            colorHex = 0xFFA78BFA,
            summaryLines = listOf("342", "348")
        ),
        BusCorridor(
            id = "medano",
            name = "Jižní pobřeží",
            colorHex = 0xFFA3E635,
            summaryLines = listOf("408", "410", "411", "470")
        )
    )

    val nodes: List<NetworkNode> = listOf(
        // Metropolitan & Anaga
        NetworkNode(
            id = "santa_cruz",
            name = "Intercambiador Sta. Cruz",
            shortLabel = "Sta. Cruz",
            x = 0.80f,
            y = 0.30f,
            isTransferHub = true,
            region = "Metropolitní oblast",
            lines = listOf("014", "015", "020", "102", "103", "105", "110", "111", "120", "910", "946")
        ),
        NetworkNode(
            id = "la_cuesta",
            name = "La Cuesta (T)",
            shortLabel = "La Cuesta",
            x = 0.75f,
            y = 0.27f,
            isTransferHub = true,
            region = "Metropolitní oblast",
            lines = listOf("014", "026", "228")
        ),
        NetworkNode(
            id = "la_laguna",
            name = "Intercambiador La Laguna",
            shortLabel = "La Laguna",
            x = 0.70f,
            y = 0.25f,
            isTransferHub = true,
            region = "Metropolitní oblast",
            lines = listOf("014", "015", "020", "050", "051", "076", "077", "102", "103", "105", "108", "253")
        ),
        NetworkNode(
            id = "tfn",
            name = "Aeropuerto Tenerife Norte (TFN)",
            shortLabel = "Letiště TFN",
            x = 0.64f,
            y = 0.25f,
            isTransferHub = true,
            region = "Metropolitní oblast",
            lines = listOf("020", "030", "102", "108", "343")
        ),

        // Northeast Coast: Tegueste -> Tejina -> Bajamar -> Punta del Hidalgo
        NetworkNode(
            id = "tegueste",
            name = "Tegueste",
            shortLabel = "Tegueste",
            x = 0.70f,
            y = 0.21f,
            isTransferHub = false,
            region = "Tegueste · Severovýchod",
            lines = listOf("050", "051", "052", "105")
        ),
        NetworkNode(
            id = "tejina",
            name = "Tejina (T)",
            shortLabel = "Tejina",
            x = 0.66f,
            y = 0.19f,
            isTransferHub = true,
            region = "Pobřeží La Laguna",
            lines = listOf("050", "051", "057", "105", "224")
        ),
        NetworkNode(
            id = "valle_guerra",
            name = "Valle de Guerra",
            shortLabel = "Valle Guerra",
            x = 0.62f,
            y = 0.20f,
            isTransferHub = false,
            region = "Pobřeží La Laguna",
            lines = listOf("051", "057", "224")
        ),
        NetworkNode(
            id = "bajamar",
            name = "Bajamar",
            shortLabel = "Bajamar",
            x = 0.67f,
            y = 0.15f,
            isTransferHub = false,
            region = "Pobřeží La Laguna",
            lines = listOf("050", "105", "224")
        ),
        NetworkNode(
            id = "punta_hidalgo",
            name = "Punta del Hidalgo",
            shortLabel = "Punta Hidalgo",
            x = 0.72f,
            y = 0.13f,
            isTransferHub = false,
            region = "Pobřeží La Laguna",
            lines = listOf("050", "105", "224")
        ),

        // Anaga
        NetworkNode(
            id = "san_andres",
            name = "San Andrés",
            shortLabel = "San Andrés",
            x = 0.85f,
            y = 0.26f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("910", "945", "946", "947")
        ),
        NetworkNode(
            id = "teresitas",
            name = "Playa de Las Teresitas",
            shortLabel = "Las Teresitas",
            x = 0.89f,
            y = 0.25f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("910")
        ),
        NetworkNode(
            id = "cruz_del_carmen",
            name = "Cruz del Carmen",
            shortLabel = "Cruz Carmen",
            x = 0.77f,
            y = 0.20f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("076", "077", "273", "275")
        ),
        NetworkNode(
            id = "taganana",
            name = "Taganana",
            shortLabel = "Taganana",
            x = 0.83f,
            y = 0.17f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("946")
        ),
        NetworkNode(
            id = "almaciga",
            name = "Almáciga",
            shortLabel = "Almáciga",
            x = 0.88f,
            y = 0.15f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("946")
        ),
        NetworkNode(
            id = "igueste",
            name = "Igueste de San Andrés",
            shortLabel = "Igueste",
            x = 0.90f,
            y = 0.21f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("945")
        ),
        NetworkNode(
            id = "chamorga",
            name = "Chamorga",
            shortLabel = "Chamorga",
            x = 0.94f,
            y = 0.17f,
            isTransferHub = false,
            region = "Anaga · Severovýchod",
            lines = listOf("947")
        ),

        // North TF-5 corridor
        NetworkNode(
            id = "tacoronte",
            name = "Tacoronte (T)",
            shortLabel = "Tacoronte",
            x = 0.58f,
            y = 0.27f,
            isTransferHub = true,
            region = "Sever · TF-5",
            lines = listOf("012", "023", "051", "057", "102", "108")
        ),
        NetworkNode(
            id = "el_sauzal",
            name = "El Sauzal (T)",
            shortLabel = "El Sauzal",
            x = 0.53f,
            y = 0.30f,
            isTransferHub = true,
            region = "Sever · TF-5",
            lines = listOf("101", "102", "108")
        ),
        NetworkNode(
            id = "santa_ursula",
            name = "Santa Úrsula",
            shortLabel = "Sta. Úrsula",
            x = 0.49f,
            y = 0.33f,
            isTransferHub = false,
            region = "Sever · TF-5",
            lines = listOf("101", "102", "108")
        ),
        NetworkNode(
            id = "la_orotava",
            name = "Estación La Orotava (T)",
            shortLabel = "La Orotava",
            x = 0.45f,
            y = 0.37f,
            isTransferHub = true,
            region = "Údolí La Orotava",
            lines = listOf("101", "102", "108", "345", "348", "352")
        ),
        NetworkNode(
            id = "puerto_cruz",
            name = "Estación Puerto de la Cruz",
            shortLabel = "Puerto Cruz",
            x = 0.41f,
            y = 0.32f,
            isTransferHub = true,
            region = "Severní pobřeží",
            lines = listOf("102", "103", "325", "343", "348", "352", "363")
        ),
        NetworkNode(
            id = "los_realejos",
            name = "Los Realejos (T)",
            shortLabel = "Realejos",
            x = 0.36f,
            y = 0.37f,
            isTransferHub = true,
            region = "Sever · TF-5",
            lines = listOf("108", "325", "352", "354", "363")
        ),
        NetworkNode(
            id = "san_juan_rambla",
            name = "San Juan de la Rambla",
            shortLabel = "S. Juan Rambla",
            x = 0.31f,
            y = 0.39f,
            isTransferHub = false,
            region = "Sever · TF-5",
            lines = listOf("108", "325", "363")
        ),
        NetworkNode(
            id = "icod",
            name = "Estación Icod de los Vinos (T)",
            shortLabel = "Icod",
            x = 0.26f,
            y = 0.43f,
            isTransferHub = true,
            region = "Severozápad",
            lines = listOf("108", "325", "354", "360", "363", "460")
        ),
        NetworkNode(
            id = "garachico",
            name = "Garachico",
            shortLabel = "Garachico",
            x = 0.20f,
            y = 0.44f,
            isTransferHub = false,
            region = "Severozápad",
            lines = listOf("363")
        ),
        NetworkNode(
            id = "los_silos",
            name = "Los Silos",
            shortLabel = "Los Silos",
            x = 0.15f,
            y = 0.46f,
            isTransferHub = false,
            region = "Severozápad",
            lines = listOf("363")
        ),
        NetworkNode(
            id = "buenavista",
            name = "Buenavista del Norte (T)",
            shortLabel = "Buenavista",
            x = 0.10f,
            y = 0.48f,
            isTransferHub = true,
            region = "Teno · Severozápad",
            lines = listOf("355", "363", "369")
        ),

        // Teide mountain corridor
        NetworkNode(
            id = "el_portillo",
            name = "El Teide – El Portillo (T)",
            shortLabel = "El Portillo",
            x = 0.45f,
            y = 0.49f,
            isTransferHub = true,
            region = "Národní park Teide",
            lines = listOf("342", "348")
        ),
        NetworkNode(
            id = "teleferico_teide",
            name = "Teleférico del Teide",
            shortLabel = "Teleférico",
            x = 0.40f,
            y = 0.56f,
            isTransferHub = false,
            region = "Národní park Teide",
            lines = listOf("342", "348")
        ),
        NetworkNode(
            id = "parador_canadas",
            name = "Parador de Las Cañadas",
            shortLabel = "Las Cañadas",
            x = 0.37f,
            y = 0.63f,
            isTransferHub = false,
            region = "Národní park Teide",
            lines = listOf("342", "348")
        ),
        NetworkNode(
            id = "vilaflor",
            name = "Vilaflor",
            shortLabel = "Vilaflor",
            x = 0.36f,
            y = 0.74f,
            isTransferHub = false,
            region = "Jižní svahy",
            lines = listOf("342", "474", "482")
        ),

        // West Teno corridor
        NetworkNode(
            id = "masca",
            name = "Masca",
            shortLabel = "Masca",
            x = 0.14f,
            y = 0.55f,
            isTransferHub = false,
            region = "Masiv Teno",
            lines = listOf("355")
        ),
        NetworkNode(
            id = "santiago_teide",
            name = "Santiago del Teide (T)",
            shortLabel = "Santiago T.",
            x = 0.21f,
            y = 0.59f,
            isTransferHub = true,
            region = "Západ",
            lines = listOf("325", "355", "460", "462")
        ),
        NetworkNode(
            id = "los_gigantes",
            name = "Acantilados de Los Gigantes",
            shortLabel = "Los Gigantes",
            x = 0.12f,
            y = 0.65f,
            isTransferHub = false,
            region = "Západní pobřeží",
            lines = listOf("325", "473", "477")
        ),
        NetworkNode(
            id = "puerto_santiago",
            name = "Puerto de Santiago",
            shortLabel = "P. Santiago",
            x = 0.15f,
            y = 0.69f,
            isTransferHub = false,
            region = "Západní pobřeží",
            lines = listOf("325", "473", "477")
        ),
        NetworkNode(
            id = "tamaimo",
            name = "Tamaimo (T)",
            shortLabel = "Tamaimo",
            x = 0.21f,
            y = 0.66f,
            isTransferHub = true,
            region = "Západ",
            lines = listOf("325", "460", "462", "473", "477")
        ),
        NetworkNode(
            id = "guia_isora",
            name = "Guía de Isora (T)",
            shortLabel = "Guía Isora",
            x = 0.23f,
            y = 0.72f,
            isTransferHub = true,
            region = "Jihozápad",
            lines = listOf("460", "462", "473", "477")
        ),
        NetworkNode(
            id = "alcala",
            name = "Alcalá",
            shortLabel = "Alcalá",
            x = 0.17f,
            y = 0.74f,
            isTransferHub = false,
            region = "Západní pobřeží",
            lines = listOf("473", "477")
        ),
        NetworkNode(
            id = "playa_san_juan",
            name = "Playa de San Juan",
            shortLabel = "P. San Juan",
            x = 0.20f,
            y = 0.79f,
            isTransferHub = false,
            region = "Západní pobřeží",
            lines = listOf("473", "477")
        ),
        NetworkNode(
            id = "adeje_casco",
            name = "Adeje (T)",
            shortLabel = "Adeje",
            x = 0.26f,
            y = 0.78f,
            isTransferHub = true,
            region = "Jih · Adeje",
            lines = listOf("447", "460", "471", "473")
        ),

        // South & East TF-1 corridor
        NetworkNode(
            id = "candelaria",
            name = "Candelaria (T)",
            shortLabel = "Candelaria",
            x = 0.70f,
            y = 0.45f,
            isTransferHub = true,
            region = "Východ · TF-1",
            lines = listOf("111", "120", "121", "122")
        ),
        NetworkNode(
            id = "guimar",
            name = "Estación Güímar (T)",
            shortLabel = "Güímar",
            x = 0.65f,
            y = 0.53f,
            isTransferHub = true,
            region = "Východ · TF-1",
            lines = listOf("111", "120", "121", "128")
        ),
        NetworkNode(
            id = "fasnia",
            name = "Fasnia",
            shortLabel = "Fasnia",
            x = 0.63f,
            y = 0.64f,
            isTransferHub = false,
            region = "Jihovýchod · TF-1",
            lines = listOf("032", "033", "111")
        ),
        NetworkNode(
            id = "arico",
            name = "Arico",
            shortLabel = "Arico",
            x = 0.59f,
            y = 0.73f,
            isTransferHub = false,
            region = "Jihovýchod · TF-1",
            lines = listOf("034", "035", "111")
        ),
        NetworkNode(
            id = "granadilla",
            name = "Granadilla de Abona (T)",
            shortLabel = "Granadilla",
            x = 0.49f,
            y = 0.75f,
            isTransferHub = true,
            region = "Jih · Vnitrozemí",
            lines = listOf("408", "409", "411", "416", "430", "474")
        ),
        NetworkNode(
            id = "san_isidro",
            name = "San Isidro (T)",
            shortLabel = "San Isidro",
            x = 0.52f,
            y = 0.80f,
            isTransferHub = true,
            region = "Jih · TF-1",
            lines = listOf("110", "111", "408", "410", "411", "470")
        ),
        NetworkNode(
            id = "el_medano",
            name = "El Médano",
            shortLabel = "El Médano",
            x = 0.55f,
            y = 0.87f,
            isTransferHub = false,
            region = "Jižní pobřeží",
            lines = listOf("408", "410", "411", "470")
        ),
        NetworkNode(
            id = "los_abrigos",
            name = "Los Abrigos",
            shortLabel = "Los Abrigos",
            x = 0.49f,
            y = 0.90f,
            isTransferHub = false,
            region = "Jižní pobřeží",
            lines = listOf("415", "470")
        ),
        NetworkNode(
            id = "tfs",
            name = "Aeropuerto Tenerife Sur (TFS)",
            shortLabel = "Letiště TFS",
            x = 0.46f,
            y = 0.84f,
            isTransferHub = true,
            region = "Jih · Letiště",
            lines = listOf("040", "111", "343", "415", "711")
        ),
        NetworkNode(
            id = "las_galletas",
            name = "Las Galletas",
            shortLabel = "Las Galletas",
            x = 0.39f,
            y = 0.92f,
            isTransferHub = false,
            region = "Jižní pobřeží",
            lines = listOf("415", "467", "470")
        ),
        NetworkNode(
            id = "los_cristianos",
            name = "Los Cristianos (T)",
            shortLabel = "Los Cristianos",
            x = 0.32f,
            y = 0.88f,
            isTransferHub = true,
            region = "Jih · Turistické centrum",
            lines = listOf("040", "110", "111", "342", "418", "467", "470", "711")
        ),
        NetworkNode(
            id = "playa_americas",
            name = "Playa de Las Américas",
            shortLabel = "Las Américas",
            x = 0.27f,
            y = 0.86f,
            isTransferHub = false,
            region = "Jih · Pobřeží",
            lines = listOf("418", "467", "471", "473")
        ),
        NetworkNode(
            id = "costa_adeje",
            name = "Estación Costa Adeje",
            shortLabel = "Costa Adeje",
            x = 0.24f,
            y = 0.83f,
            isTransferHub = true,
            region = "Jih · Přestupní terminál",
            lines = listOf("040", "110", "111", "342", "460", "467", "473", "711")
        )
    )

    val edges: List<NetworkEdge> = listOf(
        // Metropolitan bus corridor
        NetworkEdge("santa_cruz", "la_cuesta", "metro"),
        NetworkEdge("la_cuesta", "la_laguna", "metro"),
        NetworkEdge("la_laguna", "tfn", "metro"),

        // Northeast Coast (Bajamar & Punta del Hidalgo)
        NetworkEdge("santa_cruz", "la_laguna", "northeast_coast"),
        NetworkEdge("la_laguna", "tegueste", "northeast_coast"),
        NetworkEdge("tegueste", "tejina", "northeast_coast"),
        NetworkEdge("tacoronte", "valle_guerra", "northeast_coast"),
        NetworkEdge("valle_guerra", "tejina", "northeast_coast"),
        NetworkEdge("tejina", "bajamar", "northeast_coast"),
        NetworkEdge("bajamar", "punta_hidalgo", "northeast_coast"),

        // Anaga northeast
        NetworkEdge("santa_cruz", "san_andres", "anaga"),
        NetworkEdge("san_andres", "teresitas", "anaga"),
        NetworkEdge("san_andres", "taganana", "anaga"),
        NetworkEdge("taganana", "almaciga", "anaga"),
        NetworkEdge("san_andres", "igueste", "anaga"),
        NetworkEdge("igueste", "chamorga", "anaga"),
        NetworkEdge("la_laguna", "cruz_del_carmen", "anaga"),
        NetworkEdge("cruz_del_carmen", "taganana", "anaga"),

        // North TF-5
        NetworkEdge("santa_cruz", "la_laguna", "north"),
        NetworkEdge("la_laguna", "tfn", "north"),
        NetworkEdge("tfn", "tacoronte", "north"),
        NetworkEdge("tacoronte", "el_sauzal", "north"),
        NetworkEdge("el_sauzal", "santa_ursula", "north"),
        NetworkEdge("santa_ursula", "la_orotava", "north"),
        NetworkEdge("el_sauzal", "puerto_cruz", "north"),
        NetworkEdge("la_orotava", "puerto_cruz", "north"),
        NetworkEdge("puerto_cruz", "los_realejos", "north"),
        NetworkEdge("la_orotava", "los_realejos", "north"),
        NetworkEdge("los_realejos", "san_juan_rambla", "north"),
        NetworkEdge("san_juan_rambla", "icod", "north"),
        NetworkEdge("icod", "garachico", "north"),
        NetworkEdge("garachico", "los_silos", "north"),
        NetworkEdge("los_silos", "buenavista", "north"),

        // Teide
        NetworkEdge("puerto_cruz", "la_orotava", "teide"),
        NetworkEdge("la_orotava", "el_portillo", "teide"),
        NetworkEdge("el_portillo", "teleferico_teide", "teide"),
        NetworkEdge("teleferico_teide", "parador_canadas", "teide"),
        NetworkEdge("parador_canadas", "vilaflor", "teide"),
        NetworkEdge("vilaflor", "granadilla", "teide"),
        NetworkEdge("vilaflor", "los_cristianos", "teide"),
        NetworkEdge("los_cristianos", "costa_adeje", "teide"),

        // West Teno
        NetworkEdge("icod", "santiago_teide", "west"),
        NetworkEdge("buenavista", "masca", "west"),
        NetworkEdge("masca", "santiago_teide", "west"),
        NetworkEdge("santiago_teide", "tamaimo", "west"),
        NetworkEdge("tamaimo", "los_gigantes", "west"),
        NetworkEdge("los_gigantes", "puerto_santiago", "west"),
        NetworkEdge("puerto_santiago", "alcala", "west"),
        NetworkEdge("tamaimo", "guia_isora", "west"),
        NetworkEdge("guia_isora", "adeje_casco", "west"),
        NetworkEdge("adeje_casco", "costa_adeje", "west"),
        NetworkEdge("alcala", "playa_san_juan", "west"),
        NetworkEdge("playa_san_juan", "costa_adeje", "west"),

        // South TF-1
        NetworkEdge("santa_cruz", "candelaria", "south"),
        NetworkEdge("candelaria", "guimar", "south"),
        NetworkEdge("guimar", "fasnia", "south"),
        NetworkEdge("fasnia", "arico", "south"),
        NetworkEdge("arico", "san_isidro", "south"),
        NetworkEdge("san_isidro", "tfs", "south"),
        NetworkEdge("tfs", "los_cristianos", "south"),
        NetworkEdge("los_cristianos", "playa_americas", "south"),
        NetworkEdge("playa_americas", "costa_adeje", "south"),

        // Southern coast / Medano & Granadilla branch
        NetworkEdge("granadilla", "san_isidro", "medano"),
        NetworkEdge("san_isidro", "el_medano", "medano"),
        NetworkEdge("el_medano", "los_abrigos", "medano"),
        NetworkEdge("los_abrigos", "las_galletas", "medano"),
        NetworkEdge("el_medano", "tfs", "medano"),
        NetworkEdge("las_galletas", "los_cristianos", "medano")
    )

    val fallbackBusRoutes: List<BusRouteSummary> = listOf(
        BusRouteSummary("014", "014", "Santa Cruz - La Laguna", 0xFF22C55E, false),
        BusRouteSummary("015", "015", "Santa Cruz - La Laguna (Express)", 0xFF22C55E, false),
        BusRouteSummary("020", "020", "Santa Cruz - La Laguna - Aeropuerto Norte", 0xFF22C55E, false),
        BusRouteSummary("040", "040", "Aeropuerto Sur - Los Cristianos - Costa Adeje", 0xFFF59E0B, false),
        BusRouteSummary("050", "050", "La Laguna - Tegueste - Tejina - Bajamar - Punta del Hidalgo", 0xFF06B6D4, false),
        BusRouteSummary("102", "102", "Santa Cruz - Aeropuerto Norte - Puerto de la Cruz", 0xFF38BDF8, false),
        BusRouteSummary("103", "103", "Santa Cruz - Puerto de la Cruz (Express)", 0xFF38BDF8, false),
        BusRouteSummary("105", "105", "Santa Cruz - La Laguna - Tejina - Punta del Hidalgo", 0xFF06B6D4, false),
        BusRouteSummary("108", "108", "Santa Cruz - La Orotava - Icod de los Vinos", 0xFF38BDF8, false),
        BusRouteSummary("110", "110", "Santa Cruz - Costa Adeje (Directo)", 0xFFF59E0B, false),
        BusRouteSummary("111", "111", "Santa Cruz - Aeropuerto Sur - Costa Adeje", 0xFFF59E0B, false),
        BusRouteSummary("120", "120", "Santa Cruz - Candelaria - Güímar", 0xFFF59E0B, false),
        BusRouteSummary("325", "325", "Puerto de la Cruz - Icod - Los Gigantes", 0xFF2DD4BF, false),
        BusRouteSummary("342", "342", "Costa Adeje - Vilaflor - El Teide", 0xFFA78BFA, false),
        BusRouteSummary("348", "348", "Puerto de la Cruz - La Orotava - El Teide", 0xFFA78BFA, false),
        BusRouteSummary("355", "355", "Buenavista - Masca - Santiago del Teide", 0xFF2DD4BF, false),
        BusRouteSummary("363", "363", "Puerto de la Cruz - Icod - Buenavista", 0xFF38BDF8, false),
        BusRouteSummary("408", "408", "Granadilla - San Isidro - El Médano", 0xFFA3E635, false),
        BusRouteSummary("460", "460", "Icod de los Vinos - Santiago del Teide - Costa Adeje", 0xFF2DD4BF, false),
        BusRouteSummary("473", "473", "Los Cristianos - Costa Adeje - Los Gigantes", 0xFF2DD4BF, false),
        BusRouteSummary("711", "711", "Santa Cruz - Aeropuerto Sur - Costa Adeje (Nocturno)", 0xFFF59E0B, false),
        BusRouteSummary("910", "910", "Santa Cruz - San Andrés - Playa de Las Teresitas", 0xFFF87171, false),
        BusRouteSummary("946", "946", "Santa Cruz - San Andrés - Taganana - Almáciga", 0xFFF87171, false),
        BusRouteSummary("947", "947", "Santa Cruz - San Andrés - Chamorga", 0xFFF87171, false)
    )
}
