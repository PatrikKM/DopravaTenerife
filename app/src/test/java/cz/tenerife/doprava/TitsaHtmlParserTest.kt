package cz.tenerife.doprava

import cz.tenerife.doprava.data.remote.TitsaHtmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TitsaHtmlParserTest {

    @Test
    fun parsesTableRowsWithMinutesAndInminente() {
        val html = """
            <html><body>
              <table>
                <tr><th>Línea</th><th>Destino</th><th>Tiempo</th></tr>
                <tr><td>014</td><td>LA LAGUNA</td><td>Inminente</td></tr>
                <tr><td>110</td><td>COSTA ADEJE (EXPRESS)</td><td>12 min</td></tr>
                <tr><td>102</td><td>PUERTO DE LA CRUZ</td><td>1 h 5 min</td></tr>
              </table>
            </body></html>
        """.trimIndent()

        val estimates = TitsaHtmlParser.parse(html, stopId = "9181")
        assertEquals(3, estimates.size)

        assertEquals("014", estimates[0].lineNumber)
        assertEquals("LA LAGUNA", estimates[0].destination)
        assertEquals(0, estimates[0].minutesUntilDeparture)
        assertTrue(estimates[0].isImminent)

        assertEquals("110", estimates[1].lineNumber)
        assertEquals("COSTA ADEJE (EXPRESS)", estimates[1].destination)
        assertEquals(12, estimates[1].minutesUntilDeparture)
        assertFalse(estimates[1].isImminent)

        assertEquals("102", estimates[2].lineNumber)
        assertEquals(65, estimates[2].minutesUntilDeparture)
    }

    @Test
    fun parsesMobileDivFallbackAndIgnoresBrokenHtml() {
        val mobileHtml = """
            <div class="parada">
              <div class="linea">910 - PLAYA DE LAS TERESITAS - 7 minutos</div>
              <div class="linea">905 - OFRA - Llegando</div>
            </div>
        """.trimIndent()

        val estimates = TitsaHtmlParser.parse(mobileHtml, stopId = "9181")
        assertEquals(2, estimates.size)
        assertEquals("910", estimates[0].lineNumber)
        assertEquals(7, estimates[0].minutesUntilDeparture)
        assertEquals("905", estimates[1].lineNumber)
        assertEquals(0, estimates[1].minutesUntilDeparture)
        assertTrue(estimates[1].isImminent)

        assertTrue(TitsaHtmlParser.parse("", "9181").isEmpty())
        assertTrue(TitsaHtmlParser.parse("<html><div>Sin datos</div></html>", "9181").isEmpty())
    }
}
