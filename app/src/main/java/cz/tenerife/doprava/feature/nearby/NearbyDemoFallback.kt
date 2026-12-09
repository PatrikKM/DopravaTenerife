package cz.tenerife.doprava.feature.nearby

import cz.tenerife.doprava.data.gtfs.StopGroupingHelper
import cz.tenerife.doprava.data.location.GeoPoint
import cz.tenerife.doprava.data.location.TenerifeGeoHelper
import cz.tenerife.doprava.feature.lines.RouteDiagramStop
import cz.tenerife.doprava.feature.lines.TitsaBusLineFilter
import kotlin.random.Random

/**
 * Offline fallback catalog of real Tenerife bus stops and reachable TITSA routes used when
 * the local Room GTFS database has not been downloaded yet.
 */
object NearbyDemoFallback {

    private data class FallbackWaypoint(
        val stopId: String,
        val name: String,
        val lat: Double,
        val lon: Double,
        val platform: String? = null
    )

    private data class FallbackRouteSpec(
        val routeId: String,
        val shortName: String,
        val longName: String,
        val colorHex: Long,
        val estimatedMinutes: Int,
        val stops: List<FallbackWaypoint>
    )

    private data class FallbackStopSeed(
        val stopId: String,
        val stopCode: String,
        val name: String,
        val lat: Double,
        val lon: Double,
        val areaLabel: String,
        val isBidirectional: Boolean,
        val routes: List<FallbackRouteSpec>
    )

    private val wpSantaCruz = FallbackWaypoint("9181", "INTERCAMBIADOR STA. CRUZ (T)", 28.4596, -16.2507, "Dársena")
    private val wpTresMayo = FallbackWaypoint("9182", "TRES DE MAYO (T)", 28.4581, -16.2554)
    private val wpMeridiano = FallbackWaypoint("9185", "MERIDIANO", 28.4563, -16.2572)
    private val wpLaLaguna = FallbackWaypoint("2625", "INTERCAMBIADOR LA LAGUNA (T)", 28.4813, -16.3177, "Dársena")
    private val wpTfn = FallbackWaypoint("2800", "AEROPUERTO TENERIFE NORTE (T)", 28.4826, -16.3414)
    private val wpTacoronte = FallbackWaypoint("3120", "TACORONTE (T)", 28.4801, -16.4130)
    private val wpPuertoCruz = FallbackWaypoint("5090", "ESTACIÓN PUERTO DE LA CRUZ (T)", 28.4143, -16.5504, "Dársena 1")
    private val wpLaOrotava = FallbackWaypoint("4310", "ESTACIÓN LA OROTAVA (T)", 28.3910, -16.5236)
    private val wpIcod = FallbackWaypoint("4500", "ESTACIÓN ICOD DE LOS VINOS (T)", 28.3665, -16.7185)
    private val wpTegueste = FallbackWaypoint("1290", "TEGUESTE", 28.5234, -16.3367)
    private val wpTejina = FallbackWaypoint("1310", "TEJINA (T)", 28.5326, -16.3609)
    private val wpValleGuerra = FallbackWaypoint("1315", "VALLE DE GUERRA", 28.5180, -16.3854)
    private val wpBajamar = FallbackWaypoint("1321", "BAJAMAR", 28.5554, -16.3458)
    private val wpPuntaHidalgo = FallbackWaypoint("1327", "PUNTA DEL HIDALGO", 28.5718, -16.3274)
    private val wpSanAndres = FallbackWaypoint("9240", "SAN ANDRÉS", 28.5048, -16.1912)
    private val wpTeresitas = FallbackWaypoint("9245", "PLAYA DE LAS TERESITAS", 28.5086, -16.1859)
    private val wpTaganana = FallbackWaypoint("9260", "TAGANANA", 28.5594, -16.2163)
    private val wpAlmaciga = FallbackWaypoint("9265", "ALMÁCIGA", 28.5711, -16.2038)
    private val wpCandelaria = FallbackWaypoint("7010", "CANDELARIA (T)", 28.3547, -16.3702)
    private val wpSanIsidro = FallbackWaypoint("7510", "SAN ISIDRO (T)", 28.0757, -16.5567)
    private val wpTfs = FallbackWaypoint("7571", "AEROPUERTO TENERIFE SUR (T)", 28.0445, -16.5724)
    private val wpElMedano = FallbackWaypoint("7520", "EL MÉDANO", 28.0462, -16.5364)
    private val wpLosCristianos = FallbackWaypoint("7140", "LOS CRISTIANOS (T)", 28.0539, -16.7155)
    private val wpPlayaAmericas = FallbackWaypoint("7155", "PLAYA DE LAS AMÉRICAS", 28.0679, -16.7311)
    private val wpCostaAdeje = FallbackWaypoint("7164", "ESTACIÓN COSTA ADEJE (T)", 28.0793, -16.7294, "Dársena")
    private val wpLosGigantes = FallbackWaypoint("6220", "LOS GIGANTES", 28.2442, -16.8414)
    private val wpVilaflor = FallbackWaypoint("7280", "VILAFLOR", 28.1588, -16.6365)
    private val wpElTeide = FallbackWaypoint("7295", "TELEFÉRICO DEL TEIDE", 28.2546, -16.6251)

    private val demoStopSeeds: List<FallbackStopSeed> = listOf(
        // Santa Cruz de Tenerife
        FallbackStopSeed(
            stopId = "9181",
            stopCode = "9181",
            name = "Intercambiador Sta. Cruz (T)",
            lat = 28.4596,
            lon = -16.2507,
            areaLabel = "Santa Cruz de Tenerife",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("015", "015", "Santa Cruz - La Laguna (Express)", 0xFF22C55E, 15, listOf(wpSantaCruz, wpTresMayo, wpLaLaguna)),
                FallbackRouteSpec("103", "103", "Santa Cruz - Puerto de la Cruz (Express)", 0xFF38BDF8, 42, listOf(wpSantaCruz, wpTfn, wpTacoronte, wpPuertoCruz)),
                FallbackRouteSpec("111", "111", "Santa Cruz - Aeropuerto Sur - Costa Adeje", 0xFFF59E0B, 68, listOf(wpSantaCruz, wpCandelaria, wpSanIsidro, wpTfs, wpLosCristianos, wpCostaAdeje)),
                FallbackRouteSpec("910", "910", "Santa Cruz - San Andrés - Las Teresitas", 0xFFF87171, 24, listOf(wpSantaCruz, wpSanAndres, wpTeresitas))
            )
        ),
        FallbackStopSeed(
            stopId = "9182",
            stopCode = "9182",
            name = "Tres de Mayo (T)",
            lat = 28.4581,
            lon = -16.2554,
            areaLabel = "Santa Cruz de Tenerife",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("014", "014", "Santa Cruz - La Laguna", 0xFF22C55E, 25, listOf(wpTresMayo, wpLaLaguna)),
                FallbackRouteSpec("102", "102", "Santa Cruz - Puerto de la Cruz", 0xFF38BDF8, 52, listOf(wpTresMayo, wpLaLaguna, wpTfn, wpTacoronte, wpPuertoCruz))
            )
        ),
        FallbackStopSeed(
            stopId = "9185",
            stopCode = "9185",
            name = "Meridiano",
            lat = 28.4563,
            lon = -16.2572,
            areaLabel = "Santa Cruz de Tenerife",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("120", "120", "Santa Cruz - Candelaria - Güímar", 0xFFF59E0B, 28, listOf(wpMeridiano, wpCandelaria)),
                FallbackRouteSpec("934", "934", "Circular Santa Cruz", 0xFFFB923C, 18, listOf(wpMeridiano, wpTresMayo, wpSantaCruz))
            )
        ),

        // San Cristóbal de La Laguna
        FallbackStopSeed(
            stopId = "2625",
            stopCode = "2625",
            name = "Intercambiador La Laguna (T)",
            lat = 28.4813,
            lon = -16.3177,
            areaLabel = "San Cristóbal de La Laguna",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("050", "050", "La Laguna - Bajamar - Punta del Hidalgo", 0xFF06B6D4, 34, listOf(wpLaLaguna, wpTegueste, wpTejina, wpBajamar, wpPuntaHidalgo)),
                FallbackRouteSpec("015", "015", "La Laguna - Santa Cruz (Express)", 0xFF22C55E, 15, listOf(wpLaLaguna, wpSantaCruz)),
                FallbackRouteSpec("020", "020", "La Laguna - Aeropuerto Norte - Santa Cruz", 0xFF22C55E, 14, listOf(wpLaLaguna, wpTfn, wpSantaCruz))
            )
        ),
        FallbackStopSeed(
            stopId = "2630",
            stopCode = "2630",
            name = "Trinidad / Universidad",
            lat = 28.4839,
            lon = -16.3160,
            areaLabel = "San Cristóbal de La Laguna",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("051", "051", "La Laguna - Tejina - Valle de Guerra", 0xFF06B6D4, 24, listOf(FallbackWaypoint("2630", "TRINIDAD / UNIVERSIDAD", 28.4839, -16.3160), wpTegueste, wpTejina, wpValleGuerra)),
                FallbackRouteSpec("105", "105", "Santa Cruz - La Laguna - Punta del Hidalgo", 0xFF06B6D4, 38, listOf(FallbackWaypoint("2630", "TRINIDAD / UNIVERSIDAD", 28.4839, -16.3160), wpTegueste, wpTejina, wpBajamar, wpPuntaHidalgo))
            )
        ),
        FallbackStopSeed(
            stopId = "2635",
            stopCode = "2635",
            name = "Plaza del Cristo",
            lat = 28.4898,
            lon = -16.3125,
            areaLabel = "San Cristóbal de La Laguna",
            isBidirectional = false,
            routes = listOf(
                FallbackRouteSpec("076", "076", "La Laguna - Cruz del Carmen - Afur", 0xFFF87171, 28, listOf(FallbackWaypoint("2635", "PLAZA DEL CRISTO", 28.4898, -16.3125), FallbackWaypoint("2670", "CRUZ DEL CARMEN (T)", 28.5306, -16.2804)))
            )
        ),

        // Punta del Hidalgo / Bajamar
        FallbackStopSeed(
            stopId = "1327",
            stopCode = "1327",
            name = "Punta del Hidalgo",
            lat = 28.5718,
            lon = -16.3274,
            areaLabel = "Punta del Hidalgo",
            isBidirectional = false,
            routes = listOf(
                FallbackRouteSpec("050", "050", "Punta del Hidalgo - Bajamar - Tejina - La Laguna", 0xFF06B6D4, 34, listOf(wpPuntaHidalgo, wpBajamar, wpTejina, wpTegueste, wpLaLaguna)),
                FallbackRouteSpec("105", "105", "Punta del Hidalgo - La Laguna - Santa Cruz", 0xFF06B6D4, 48, listOf(wpPuntaHidalgo, wpBajamar, wpTejina, wpLaLaguna, wpSantaCruz))
            )
        ),
        FallbackStopSeed(
            stopId = "1324",
            stopCode = "1324",
            name = "El Homicián",
            lat = 28.5679,
            lon = -16.3309,
            areaLabel = "Punta del Hidalgo",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("050", "050", "Bajamar - Tejina - La Laguna", 0xFF06B6D4, 30, listOf(FallbackWaypoint("1324", "EL HOMICIÁN", 28.5679, -16.3309), wpBajamar, wpTejina, wpLaLaguna))
            )
        ),
        FallbackStopSeed(
            stopId = "1321",
            stopCode = "1321",
            name = "Bajamar",
            lat = 28.5554,
            lon = -16.3458,
            areaLabel = "Bajamar · Pobřeží",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("050", "050", "Bajamar - Tejina - La Laguna", 0xFF06B6D4, 26, listOf(wpBajamar, wpTejina, wpTegueste, wpLaLaguna)),
                FallbackRouteSpec("224", "224", "La Laguna - Valle de Guerra - Tejina - Punta del Hidalgo", 0xFF06B6D4, 15, listOf(wpBajamar, wpPuntaHidalgo))
            )
        ),

        // San Andrés & Las Teresitas
        FallbackStopSeed(
            stopId = "9240",
            stopCode = "9240",
            name = "San Andrés",
            lat = 28.5048,
            lon = -16.1912,
            areaLabel = "San Andrés · Anaga",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("910", "910", "Santa Cruz - San Andrés - Las Teresitas", 0xFFF87171, 20, listOf(wpSanAndres, wpSantaCruz)),
                FallbackRouteSpec("946", "946", "Santa Cruz - San Andrés - Taganana - Almáciga", 0xFFF87171, 32, listOf(wpSanAndres, wpTaganana, wpAlmaciga))
            )
        ),
        FallbackStopSeed(
            stopId = "9245",
            stopCode = "9245",
            name = "Playa de Las Teresitas",
            lat = 28.5086,
            lon = -16.1859,
            areaLabel = "San Andrés · Anaga",
            isBidirectional = false,
            routes = listOf(
                FallbackRouteSpec("910", "910", "Las Teresitas - San Andrés - Santa Cruz", 0xFFF87171, 24, listOf(wpTeresitas, wpSanAndres, wpSantaCruz))
            )
        ),
        FallbackStopSeed(
            stopId = "9242",
            stopCode = "9242",
            name = "El Cercado",
            lat = 28.5089,
            lon = -16.1948,
            areaLabel = "San Andrés · Anaga",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("945", "945", "Santa Cruz - San Andrés - Igueste de San Andrés", 0xFFF87171, 18, listOf(FallbackWaypoint("9242", "EL CERCADO", 28.5089, -16.1948), FallbackWaypoint("9252", "IGUESTE DE SAN ANDRÉS", 28.5262, -16.1539)))
            )
        ),

        // Puerto de la Cruz
        FallbackStopSeed(
            stopId = "5090",
            stopCode = "5090",
            name = "Estación Puerto de la Cruz (T)",
            lat = 28.4143,
            lon = -16.5504,
            areaLabel = "Puerto de la Cruz",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("103", "103", "Puerto de la Cruz - Santa Cruz (Express)", 0xFF38BDF8, 42, listOf(wpPuertoCruz, wpTacoronte, wpTfn, wpSantaCruz)),
                FallbackRouteSpec("325", "325", "Puerto de la Cruz - Icod - Los Gigantes", 0xFF2DD4BF, 75, listOf(wpPuertoCruz, wpIcod, wpLosGigantes)),
                FallbackRouteSpec("348", "348", "Puerto de la Cruz - La Orotava - El Teide", 0xFFA78BFA, 65, listOf(wpPuertoCruz, wpLaOrotava, wpElTeide))
            )
        ),
        FallbackStopSeed(
            stopId = "5095",
            stopCode = "5095",
            name = "Plaza Reyes Católicos",
            lat = 28.4158,
            lon = -16.5446,
            areaLabel = "Puerto de la Cruz",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("352", "352", "Puerto de la Cruz - La Orotava (Circular)", 0xFF38BDF8, 22, listOf(FallbackWaypoint("5095", "PLAZA REYES CATÓLICOS", 28.4158, -16.5446), wpLaOrotava)),
                FallbackRouteSpec("363", "363", "Puerto de la Cruz - Icod - Buenavista", 0xFF38BDF8, 48, listOf(FallbackWaypoint("5095", "PLAZA REYES CATÓLICOS", 28.4158, -16.5446), wpIcod))
            )
        ),
        FallbackStopSeed(
            stopId = "5102",
            stopCode = "5102",
            name = "El Risco / Jardín Botánico",
            lat = 28.4112,
            lon = -16.5357,
            areaLabel = "Puerto de la Cruz",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("102", "102", "Puerto de la Cruz - La Laguna - Santa Cruz", 0xFF38BDF8, 50, listOf(FallbackWaypoint("5102", "EL RISCO / JARDÍN BOTÁNICO", 28.4112, -16.5357), wpTacoronte, wpTfn, wpSantaCruz))
            )
        ),

        // Costa Adeje & Los Cristianos
        FallbackStopSeed(
            stopId = "7164",
            stopCode = "7164",
            name = "Estación Costa Adeje (T)",
            lat = 28.0793,
            lon = -16.7294,
            areaLabel = "Costa Adeje · Jih",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("110", "110", "Costa Adeje - Santa Cruz (Directo)", 0xFFF59E0B, 60, listOf(wpCostaAdeje, wpSanIsidro, wpSantaCruz)),
                FallbackRouteSpec("040", "040", "Costa Adeje - Los Cristianos - Aeropuerto Sur", 0xFFF59E0B, 25, listOf(wpCostaAdeje, wpLosCristianos, wpTfs)),
                FallbackRouteSpec("473", "473", "Los Cristianos - Costa Adeje - Los Gigantes", 0xFF2DD4BF, 46, listOf(wpCostaAdeje, wpLosGigantes)),
                FallbackRouteSpec("342", "342", "Costa Adeje - Vilaflor - El Teide", 0xFFA78BFA, 92, listOf(wpCostaAdeje, wpVilaflor, wpElTeide))
            )
        ),
        FallbackStopSeed(
            stopId = "7155",
            stopCode = "7155",
            name = "Playa de las Américas",
            lat = 28.0679,
            lon = -16.7311,
            areaLabel = "Costa Adeje · Jih",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("467", "467", "Costa Adeje - Los Cristianos - Las Galletas", 0xFFF59E0B, 24, listOf(wpPlayaAmericas, wpLosCristianos)),
                FallbackRouteSpec("111", "111", "Costa Adeje - Aeropuerto Sur - Santa Cruz", 0xFFF59E0B, 70, listOf(wpPlayaAmericas, wpLosCristianos, wpTfs, wpSantaCruz))
            )
        ),
        FallbackStopSeed(
            stopId = "7140",
            stopCode = "7140",
            name = "Los Cristianos (T)",
            lat = 28.0539,
            lon = -16.7155,
            areaLabel = "Los Cristianos",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("040", "040", "Costa Adeje - Los Cristianos - Aeropuerto Sur", 0xFFF59E0B, 18, listOf(wpLosCristianos, wpTfs)),
                FallbackRouteSpec("473", "473", "Los Cristianos - Costa Adeje - Los Gigantes", 0xFF2DD4BF, 55, listOf(wpLosCristianos, wpPlayaAmericas, wpCostaAdeje, wpLosGigantes))
            )
        ),

        // El Médano & Aeropuerto Sur
        FallbackStopSeed(
            stopId = "7520",
            stopCode = "7520",
            name = "El Médano",
            lat = 28.0462,
            lon = -16.5364,
            areaLabel = "El Médano · Jih",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("408", "408", "El Médano - San Isidro - Granadilla", 0xFFA3E635, 18, listOf(wpElMedano, wpSanIsidro)),
                FallbackRouteSpec("470", "470", "El Médano - Los Abrigos - Los Cristianos", 0xFFA3E635, 34, listOf(wpElMedano, wpLosCristianos))
            )
        ),
        FallbackStopSeed(
            stopId = "7510",
            stopCode = "7510",
            name = "San Isidro (T)",
            lat = 28.0757,
            lon = -16.5567,
            areaLabel = "San Isidro · El Médano",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("111", "111", "Santa Cruz - San Isidro - Aeropuerto Sur - Costa Adeje", 0xFFF59E0B, 25, listOf(wpSanIsidro, wpTfs, wpLosCristianos, wpCostaAdeje)),
                FallbackRouteSpec("408", "408", "Granadilla - San Isidro - El Médano", 0xFFA3E635, 12, listOf(wpSanIsidro, wpElMedano))
            )
        ),
        FallbackStopSeed(
            stopId = "7571",
            stopCode = "7571",
            name = "Aeropuerto Tenerife Sur (T)",
            lat = 28.0445,
            lon = -16.5724,
            areaLabel = "Aeropuerto Tenerife Sur",
            isBidirectional = true,
            routes = listOf(
                FallbackRouteSpec("040", "040", "Aeropuerto Sur - Los Cristianos - Costa Adeje", 0xFFF59E0B, 22, listOf(wpTfs, wpLosCristianos, wpCostaAdeje)),
                FallbackRouteSpec("111", "111", "Costa Adeje - Aeropuerto Sur - Santa Cruz", 0xFFF59E0B, 48, listOf(wpTfs, wpSanIsidro, wpCandelaria, wpSantaCruz))
            )
        )
    )

    private val demoAnchors: List<GeoPoint> = listOf(
        GeoPoint(28.4590, -16.2520), // Santa Cruz
        GeoPoint(28.4820, -16.3170), // La Laguna
        GeoPoint(28.5712, -16.3282), // Punta del Hidalgo
        GeoPoint(28.5055, -16.1905), // San Andrés
        GeoPoint(28.4140, -16.5485), // Puerto de la Cruz
        GeoPoint(28.0785, -16.7298), // Costa Adeje
        GeoPoint(28.0545, -16.7160), // Los Cristianos
        GeoPoint(28.0470, -16.5370)  // El Médano
    )

    fun pickRandomDemoPoint(
        previousPoint: GeoPoint?,
        random: Random = Random.Default
    ): GeoPoint {
        val candidates = if (previousPoint == null) {
            demoAnchors
        } else {
            demoAnchors.filter { anchor ->
                StopGroupingHelper.distanceMeters(
                    anchor.latitude,
                    anchor.longitude,
                    previousPoint.latitude,
                    previousPoint.longitude
                ) > 3_000.0
            }.ifEmpty { demoAnchors }
        }
        val picked = candidates[random.nextInt(candidates.size)]
        return TenerifeGeoHelper.randomPointNear(picked, minMeters = 70.0, maxMeters = 320.0, random = random)
    }

    fun findNearestStops(
        origin: GeoPoint,
        limit: Int = 3
    ): NearbyLookupResult {
        val rankedSeeds = demoStopSeeds
            .map { seed ->
                val dist = StopGroupingHelper.distanceMeters(
                    origin.latitude,
                    origin.longitude,
                    seed.lat,
                    seed.lon
                )
                seed to dist
            }
            .sortedBy { it.second }
            .take(limit)

        val items = rankedSeeds.mapIndexed { index, (seed, dist) ->
            NearbyStopItem(
                rank = index + 1,
                primaryStopId = seed.stopId,
                stopCode = seed.stopCode,
                allStopIds = listOf(seed.stopId),
                allStopCodes = listOf(seed.stopCode),
                name = seed.name,
                latitude = seed.lat,
                longitude = seed.lon,
                distanceMeters = dist,
                walkingMinutes = TenerifeGeoHelper.estimateWalkingMinutes(dist),
                isTransferHub = TitsaBusLineFilter.isTransferStopName(seed.name),
                isBidirectional = seed.isBidirectional,
                lineBadges = seed.routes.map { LineBadgeInfo(it.shortName, it.colorHex) }.distinctBy { it.shortName }
            )
        }

        val areaLabel = rankedSeeds.firstOrNull()?.first?.areaLabel ?: "Tenerife"
        return NearbyLookupResult(
            areaLabel = areaLabel,
            stops = items,
            isOfflineFallback = true
        )
    }

    fun getRoutesForStop(stopId: String): List<ReachableRoute> {
        val seed = demoStopSeeds.firstOrNull { it.stopId == stopId } ?: return emptyList()
        return seed.routes.mapIndexed { idx, spec ->
            val onwardStops = spec.stops.mapIndexed { stopIdx, wp ->
                RouteDiagramStop(
                    stopId = wp.stopId,
                    stopCode = wp.stopId,
                    name = wp.name,
                    isTransferHub = TitsaBusLineFilter.isTransferStopName(wp.name),
                    platformCode = wp.platform,
                    sequence = stopIdx + 1,
                    latitude = wp.lat,
                    longitude = wp.lon
                )
            }
            ReachableRoute(
                key = "${spec.routeId}_demo_$idx",
                routeId = spec.routeId,
                shortName = spec.shortName,
                longName = spec.longName,
                colorHex = spec.colorHex,
                destinationName = spec.stops.lastOrNull()?.name ?: spec.longName,
                estimatedMinutes = spec.estimatedMinutes,
                onwardStops = onwardStops,
                keyStops = NearbyStopClusterer.buildKeyStops(onwardStops)
            )
        }
    }
}
