package cz.tenerife.doprava

import cz.tenerife.doprava.data.gtfs.GtfsTimeParser
import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import cz.tenerife.doprava.data.local.gtfs.RawCandidateTripStopRow
import cz.tenerife.doprava.data.local.gtfs.RawDirectLegRow
import cz.tenerife.doprava.data.local.gtfs.RawTripStopTimeRow
import cz.tenerife.doprava.feature.planner.GtfsRoutePlannerEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RoutePlannerEngineTest {

    private val engine = GtfsRoutePlannerEngine()
    private val serviceDate = LocalDate.of(2026, 12, 9)
    private val canaryZone = ZoneId.of("Atlantic/Canary")

    private fun stop(
        id: String,
        name: String,
        lat: Double,
        lon: Double,
        parent: String? = null
    ) = GtfsStopEntity(
        stopId = id,
        stopCode = id,
        stopName = name,
        stopLat = lat,
        stopLon = lon,
        locationType = 0,
        parentStation = parent,
        platformCode = null
    )

    @Test
    fun `direct trip produces zero-transfer candidate and compatible departureId`() {
        val row = RawDirectLegRow(
            tripId = "T_DIRECT_1",
            routeId = "R_102",
            routeShortName = "102",
            routeLongName = "Santa Cruz - Puerto de la Cruz",
            routeColor = "16A34A",
            serviceId = "SVC_1",
            tripHeadsign = "PUERTO DE LA CRUZ",
            directionId = 0,
            boardStopId = "9181",
            boardStopCode = "9181",
            boardStopName = "INTERCAMBIADOR STA.CRUZ",
            boardPlatformCode = "14",
            boardSequence = 2,
            boardDepartureSeconds = 36_000, // 10:00
            alightStopId = "5090",
            alightStopCode = "5090",
            alightStopName = "ESTACION PUERTO DE LA CRUZ",
            alightSequence = 10,
            alightArrivalSeconds = 39_000 // 10:50
        )

        val candidates = engine.planDirectCandidates(
            listOf(GtfsRoutePlannerEngine.TimedDirectRow(dayOffset = 0, serviceDate = serviceDate, row = row))
        )

        assertEquals(1, candidates.size)
        val cand = candidates.first()
        assertEquals(0, cand.transferCount)
        assertEquals(36_000L, cand.departureSeconds)
        assertEquals(39_000L, cand.arrivalSeconds)

        // Check encoded departureId format expected by GtfsDepartureRepository
        val expectedId = "gtfs:${GtfsTimeParser.formatGtfsDate(serviceDate)}:2:T_DIRECT_1"
        assertEquals(expectedId, "gtfs:${GtfsTimeParser.formatGtfsDate(cand.legs.first().serviceDate)}:${cand.legs.first().boardingSequence}:${cand.legs.first().tripId}")
    }

    @Test
    fun `one transfer at same stop validates minimum 3 minute wait`() {
        val stops = mapOf(
            "A" to stop("A", "STOP A", 28.46, -16.25),
            "H" to stop("H", "TEJINA (T)", 28.53, -16.36),
            "B" to stop("B", "PUNTA DEL HIDALGO", 28.57, -16.33)
        )
        val transferIndex = engine.buildTransferIndex(stops)

        val leg1 = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T1", "R50", "050", "La Laguna - Tejina", null, "S1", "TEJINA", 0, "A", "A", "STOP A", null, 1, 36_000, 36_000)
        )
        val leg2TooTight = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T2_FAST", "R51", "051", "Tejina - Punta", null, "S1", "PUNTA", 0, "B", "B", "PUNTA DEL HIDALGO", null, 5, 37_500, 37_500)
        )
        val leg2Valid = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T2_OK", "R51", "051", "Tejina - Punta", null, "S1", "PUNTA", 0, "B", "B", "PUNTA DEL HIDALGO", null, 5, 38_100, 38_100)
        )

        val stopTimes = mapOf(
            "T1" to listOf(
                RawTripStopTimeRow("T1", "A", 1, 36_000, 36_000, 0, 0),
                RawTripStopTimeRow("T1", "H", 2, 36_900, 36_900, 0, 0) // arrives H at 10:15:00
            ),
            "T2_FAST" to listOf(
                RawTripStopTimeRow("T2_FAST", "H", 3, 37_020, 37_020, 0, 0), // 2 min wait -> rejected (< 180s)
                RawTripStopTimeRow("T2_FAST", "B", 5, 37_500, 37_500, 0, 0)
            ),
            "T2_OK" to listOf(
                RawTripStopTimeRow("T2_OK", "H", 3, 37_320, 37_320, 0, 0), // 7 min wait -> accepted
                RawTripStopTimeRow("T2_OK", "B", 5, 38_100, 38_100, 0, 0)
            )
        )

        val results = engine.planOneTransferCandidates(
            leg1Trips = listOf(leg1),
            leg1StopTimesByTripId = stopTimes,
            leg2Trips = listOf(leg2TooTight, leg2Valid),
            leg2StopTimesByTripId = stopTimes,
            transferIndex = transferIndex
        )

        assertEquals(1, results.size)
        assertEquals("T2_OK", results.first().legs[1].tripId)
        assertEquals(7, results.first().transfers.first().waitMinutes)
        assertTrue(results.first().transfers.first().isMajorHub)
    }

    @Test
    fun `one transfer across nearby opposite-side poles computes walk distance and higher buffer`() {
        // Two stops ~150m apart
        val stops = mapOf(
            "A" to stop("A", "ORIGIN", 28.40, -16.50),
            "H_WEST" to stop("H_WEST", "CRUCE SAN ANDRES", 28.50400, -16.19200),
            "H_EAST" to stop("H_EAST", "CRUCE SAN ANDRES", 28.50535, -16.19200),
            "B" to stop("B", "TAGANANA", 28.56, -16.21)
        )
        val transferIndex = engine.buildTransferIndex(stops)

        val leg1 = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T1", "R910", "910", "SC - San Andres", null, "S1", "SAN ANDRES", 0, "A", "A", "ORIGIN", null, 1, 36_000, 36_000)
        )
        val leg2ShortWait = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T2_TOO_SOON", "R946", "946", "Taganana", null, "S1", "TAGANANA", 0, "B", "B", "TAGANANA", null, 4, 38_400, 38_400)
        )
        val leg2Walkable = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T2_WALK_OK", "R946", "946", "Taganana", null, "S1", "TAGANANA", 0, "B", "B", "TAGANANA", null, 4, 38_700, 38_700)
        )

        val stopTimes = mapOf(
            "T1" to listOf(
                RawTripStopTimeRow("T1", "A", 1, 36_000, 36_000, 0, 0),
                RawTripStopTimeRow("T1", "H_WEST", 2, 36_600, 36_600, 0, 0) // 10:10
            ),
            "T2_TOO_SOON" to listOf(
                RawTripStopTimeRow("T2_TOO_SOON", "H_EAST", 2, 36_780, 36_780, 0, 0), // 3 min -> too short for 150m walk (needs >= 5 min)
                RawTripStopTimeRow("T2_TOO_SOON", "B", 4, 38_400, 38_400, 0, 0)
            ),
            "T2_WALK_OK" to listOf(
                RawTripStopTimeRow("T2_WALK_OK", "H_EAST", 2, 37_020, 37_020, 0, 0), // 7 min -> valid!
                RawTripStopTimeRow("T2_WALK_OK", "B", 4, 38_700, 38_700, 0, 0)
            )
        )

        val results = engine.planOneTransferCandidates(
            leg1Trips = listOf(leg1),
            leg1StopTimesByTripId = stopTimes,
            leg2Trips = listOf(leg2ShortWait, leg2Walkable),
            leg2StopTimesByTripId = stopTimes,
            transferIndex = transferIndex
        )

        assertEquals(1, results.size)
        val transfer = results.first().transfers.first()
        assertEquals("H_WEST", transfer.arrivalStopId)
        assertEquals("H_EAST", transfer.departureStopId)
        assertTrue(transfer.walkDistanceMeters in 120..180)
        assertEquals("T2_WALK_OK", results.first().legs[1].tripId)
    }

    @Test
    fun `smart transfer prefers major (T) hub over roadside overlap`() {
        val stops = mapOf(
            "A" to stop("A", "ORIGIN", 28.40, -16.50),
            "ROAD_X" to stop("ROAD_X", "CRUCE GENETO", 28.47, -16.29),
            "HUB_T" to stop("HUB_T", "INTERCAMBIADOR LA LAGUNA", 28.48, -16.31),
            "B" to stop("B", "DEST", 28.55, -16.35)
        )
        val transferIndex = engine.buildTransferIndex(stops)

        val leg1 = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T1", "R15", "015", "Express", null, "S1", "LA LAGUNA", 0, "A", "A", "ORIGIN", null, 1, 36_000, 36_000)
        )
        val leg2 = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T2", "R50", "050", "Norte", null, "S1", "DEST", 0, "B", "B", "DEST", null, 10, 38_400, 38_400)
        )

        val stopTimes = mapOf(
            "T1" to listOf(
                RawTripStopTimeRow("T1", "A", 1, 36_000, 36_000, 0, 0),
                RawTripStopTimeRow("T1", "ROAD_X", 2, 36_500, 36_500, 0, 0),
                RawTripStopTimeRow("T1", "HUB_T", 3, 36_800, 36_800, 0, 0)
            ),
            "T2" to listOf(
                RawTripStopTimeRow("T2", "ROAD_X", 4, 37_200, 37_200, 0, 0),
                RawTripStopTimeRow("T2", "HUB_T", 5, 37_500, 37_500, 0, 0),
                RawTripStopTimeRow("T2", "B", 10, 38_400, 38_400, 0, 0)
            )
        )

        val results = engine.planOneTransferCandidates(
            leg1Trips = listOf(leg1),
            leg1StopTimesByTripId = stopTimes,
            leg2Trips = listOf(leg2),
            leg2StopTimesByTripId = stopTimes,
            transferIndex = transferIndex
        )

        assertEquals(1, results.size)
        assertEquals("HUB_T", results.first().transfers.first().departureStopId)
    }

    @Test
    fun `two transfer hub bridged route stitches Origin to Hub1 to Hub2 to Destination`() {
        val stops = mapOf(
            "O" to stop("O", "TAGANANA", 28.56, -16.21),
            "H1" to stop("H1", "INTERCAMBIADOR STA. CRUZ", 28.46, -16.25),
            "H2" to stop("H2", "ESTACION COSTA ADEJE", 28.07, -16.73),
            "D" to stop("D", "ALCALA", 28.20, -16.83)
        )
        val transferIndex = engine.buildTransferIndex(stops)

        val leg1 = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T1", "R946", "946", "Taganana - SC", null, "S1", "SANTA CRUZ", 0, "O", "O", "TAGANANA", null, 1, 32_400, 32_400)
        )
        val bridge = GtfsRoutePlannerEngine.TimedDirectRow(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawDirectLegRow("T2", "R110", "110", "SC - Costa Adeje", null, "S1", "COSTA ADEJE", 0, "H1", "H1", "INTERCAMBIADOR STA. CRUZ", null, 1, 35_100, "H2", "H2", "ESTACION COSTA ADEJE", 2, 38_700)
        )
        val leg3 = GtfsRoutePlannerEngine.TimedCandidateTrip(
            dayOffset = 0,
            serviceDate = serviceDate,
            row = RawCandidateTripStopRow("T3", "R473", "473", "Costa Adeje - Los Gigantes", null, "S1", "LOS GIGANTES", 0, "D", "D", "ALCALA", null, 6, 40_800, 40_800)
        )

        val stopTimes = mapOf(
            "T1" to listOf(
                RawTripStopTimeRow("T1", "O", 1, 32_400, 32_400, 0, 0),
                RawTripStopTimeRow("T1", "H1", 8, 34_500, 34_500, 0, 0) // arrives H1 at 09:35 (10 min before T2 09:45)
            ),
            "T3" to listOf(
                RawTripStopTimeRow("T3", "H2", 1, 39_300, 39_300, 0, 0), // departs H2 at 10:55 (10 min after T2 10:45)
                RawTripStopTimeRow("T3", "D", 6, 40_800, 40_800, 0, 0)
            )
        )

        val twoTransfer = engine.planTwoTransferCandidates(
            leg1Trips = listOf(leg1),
            leg1StopTimesByTripId = stopTimes,
            bridgeLegs = listOf(bridge),
            leg3Trips = listOf(leg3),
            leg3StopTimesByTripId = stopTimes,
            transferIndex = transferIndex
        )

        assertEquals(1, twoTransfer.size)
        val itinerary = twoTransfer.first()
        assertEquals(3, itinerary.legs.size)
        assertEquals(2, itinerary.transfers.size)
        assertEquals("946", itinerary.legs[0].routeShortName)
        assertEquals("110", itinerary.legs[1].routeShortName)
        assertEquals("473", itinerary.legs[2].routeShortName)
        assertEquals(10, itinerary.transfers[0].waitMinutes)
        assertEquals(10, itinerary.transfers[1].waitMinutes)
    }

    @Test
    fun `post-midnight yesterday trip and tomorrow fallback order cleanly`() {
        val lateYesterday = GtfsRoutePlannerEngine.TimedDirectRow(
            dayOffset = -1,
            serviceDate = serviceDate.minusDays(1),
            row = RawDirectLegRow("T_NIGHT", "R711", "711", "Night", null, "S_Y", "SUR", 0, "A", "A", "SC", null, 1, 87_900, "B", "B", "TFS", 2, 90_000) // 24:25 -> 00:25 today!
        )
        val tomorrowMorning = GtfsRoutePlannerEngine.TimedDirectRow(
            dayOffset = 1,
            serviceDate = serviceDate.plusDays(1),
            row = RawDirectLegRow("T_TMRW", "R111", "111", "Morning", null, "S_T", "SUR", 0, "A", "A", "SC", null, 1, 21_600, "B", "B", "TFS", 2, 24_000) // +1d + 06:00 = 108_000
        )

        val candidates = engine.planDirectCandidates(listOf(tomorrowMorning, lateYesterday))
        val ranked = engine.rankAndSelectCandidates(candidates)

        assertEquals(2, ranked.size)
        assertFalse(ranked[0].isNextDay)
        assertEquals("T_NIGHT", ranked[0].legs.first().tripId)
        assertTrue(ranked[1].isNextDay)
        assertEquals("T_TMRW", ranked[1].legs.first().tripId)

        val zdtNight = GtfsTimeParser.toZonedDateTime(
            ranked[0].legs.first().serviceDate,
            87_900,
            canaryZone
        )
        assertEquals(serviceDate, zdtNight.toLocalDate())
        assertEquals(0, zdtNight.hour)
        assertEquals(25, zdtNight.minute)
    }

    @Test
    fun `pareto pruning removes strictly slower dominated options`() {
        val fastDirect = RawDirectLegRow("T_FAST", "R110", "110", "Express", null, "S1", "COSTA", 0, "A", "A", "A", null, 1, 36_600, "B", "B", "B", 2, 39_600) // 10:10 -> 11:00
        val slowerEarlierDirect = RawDirectLegRow("T_SLOW", "R111", "111", "Local", null, "S1", "COSTA", 0, "A", "A", "A", null, 1, 36_000, "B", "B", "B", 5, 40_200) // 10:00 -> 11:10 (strictly dominated by T_FAST)

        val candidates = engine.planDirectCandidates(
            listOf(
                GtfsRoutePlannerEngine.TimedDirectRow(0, serviceDate, fastDirect),
                GtfsRoutePlannerEngine.TimedDirectRow(0, serviceDate, slowerEarlierDirect)
            )
        )
        val ranked = engine.rankAndSelectCandidates(candidates)

        assertEquals(1, ranked.size)
        assertEquals("T_FAST", ranked.first().legs.first().tripId)
    }
}
