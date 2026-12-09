package cz.tenerife.doprava.data.remote

import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.core.time.CanaryClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * Fetches live bus departure countdowns by scraping TITSA's public web endpoints
 * without requiring any API key. Runs strictly on [Dispatchers.IO].
 */
class TitsaLiveScraper(
    private val okHttpClient: OkHttpClient,
    private val canaryClock: CanaryClock
) : TitsaLiveDataSource {

    override suspend fun fetchLiveDepartures(station: StationConfig): Result<LiveStopSnapshot> {
        return withContext(Dispatchers.IO) {
            val stopIds = station.titsaStopIds.filter { it.isNotBlank() }
            if (stopIds.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        tr(
                            AppLanguageState.current,
                            "Stanice ${station.stationName} nemá přiřazené TITSA stop ID.",
                            "Station ${station.stationName} has no assigned TITSA stop ID."
                        )
                    )
                )
            }

            val allEstimates = ArrayList<LiveDepartureEstimate>()
            var lastError: Throwable? = null
            var lastSuccessUrl: String? = null

            for (stopId in stopIds) {
                val primaryUrl = PRIMARY_URL_TEMPLATE.format(stopId)
                val fallbackUrl = FALLBACK_URL_TEMPLATE.format(stopId)

                val primaryResult = fetchAndParseUrl(primaryUrl, stopId)
                val primaryEstimates = primaryResult.getOrNull()
                if (!primaryEstimates.isNullOrEmpty()) {
                    allEstimates.addAll(primaryEstimates)
                    lastSuccessUrl = primaryUrl
                    continue
                }
                if (primaryResult.isFailure) {
                    lastError = primaryResult.exceptionOrNull()
                }

                val fallbackResult = fetchAndParseUrl(fallbackUrl, stopId)
                val fallbackEstimates = fallbackResult.getOrNull()
                if (!fallbackEstimates.isNullOrEmpty()) {
                    allEstimates.addAll(fallbackEstimates)
                    lastSuccessUrl = fallbackUrl
                } else if (fallbackResult.isFailure) {
                    lastError = fallbackResult.exceptionOrNull() ?: lastError
                } else if (primaryResult.isSuccess && fallbackResult.isSuccess && lastSuccessUrl == null) {
                    lastSuccessUrl = primaryUrl
                }
            }

            if (allEstimates.isNotEmpty()) {
                Result.success(
                    LiveStopSnapshot(
                        stopId = stopIds.first(),
                        fetchedAt = canaryClock.now(),
                        estimates = allEstimates,
                        sourceUrl = lastSuccessUrl ?: PRIMARY_URL_TEMPLATE.format(stopIds.first())
                    )
                )
            } else if (lastSuccessUrl != null) {
                // Server responded cleanly, but currently reports no active live countdowns
                Result.success(
                    LiveStopSnapshot(
                        stopId = stopIds.first(),
                        fetchedAt = canaryClock.now(),
                        estimates = emptyList(),
                        sourceUrl = lastSuccessUrl
                    )
                )
            } else {
                Result.failure(
                    lastError ?: IOException(
                        tr(AppLanguageState.current, "Web TITSA nevrátil žádná živá data.", "TITSA website returned no live data.")
                    )
                )
            }
        }
    }

    private fun fetchAndParseUrl(url: String, stopId: String): Result<List<LiveDepartureEstimate>> {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", MOBILE_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "es-ES,es;q=0.9,en;q=0.8")
                .get()
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(IOException("HTTP ${response.code} z $url"))
                }
                val html = response.body?.string().orEmpty()
                if (html.isBlank()) {
                    return Result.success(emptyList())
                }
                Result.success(TitsaHtmlParser.parse(html, stopId))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val PRIMARY_URL_TEMPLATE = "https://titsa.com/correspondencias.php?idc=%s"
        const val FALLBACK_URL_TEMPLATE = "https://movil.titsa.com/infoparada.php?id_parada=%s"
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
