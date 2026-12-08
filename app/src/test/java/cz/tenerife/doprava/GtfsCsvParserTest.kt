package cz.tenerife.doprava

import cz.tenerife.doprava.data.gtfs.GtfsCsvParser
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.BufferedReader
import java.io.StringReader

class GtfsCsvParserTest {

    @Test
    fun streamsRowsWithBomQuotesAndEmbeddedCommas() {
        val csv = buildString {
            append("\uFEFFstop_id,stop_code,stop_name,parent_station\n")
            append("9181_1,9181,\"INTERCAMBIADOR STA. CRUZ, DARSENA 1\",9181\n")
            append("2625,\"2625\",\"La Laguna \"\"Intercambiador\"\"\",\n")
        }

        val rows = mutableListOf<Triple<String?, String?, String?>>()
        GtfsCsvParser.stream(BufferedReader(StringReader(csv))) { row ->
            rows += Triple(
                row.get("stop_id"),
                row.get("stop_name"),
                row.get("parent_station")
            )
        }

        assertEquals(2, rows.size)
        assertEquals("9181_1", rows[0].first)
        assertEquals("INTERCAMBIADOR STA. CRUZ, DARSENA 1", rows[0].second)
        assertEquals("9181", rows[0].third)
        assertEquals("2625", rows[1].first)
        assertEquals("La Laguna \"Intercambiador\"", rows[1].second)
        assertEquals(null, rows[1].third)
    }
}
