package cz.tenerife.doprava.data.gtfs

import android.content.Context
import androidx.room.withTransaction
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.data.local.gtfs.GtfsCalendarDateEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsCalendarEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.data.local.gtfs.GtfsDatabase
import cz.tenerife.doprava.data.local.gtfs.GtfsMetadataEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsRouteEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsStopEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsStopTimeEntity
import cz.tenerife.doprava.data.local.gtfs.GtfsTripEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStreamReader
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

/**
 * Downloads the official TITSA GTFS ZIP archive and imports it into Room atomically
 * using streaming I/O so large stop_times.txt files never exhaust app memory.
 */
class GtfsSyncManager(
    private val context: Context,
    private val database: GtfsDatabase,
    private val okHttpClient: OkHttpClient,
    private val canaryClock: CanaryClock
) : GtfsSyncController {

    private val syncMutex = Mutex()
    private val _syncState = MutableStateFlow<GtfsSyncState>(GtfsSyncState.Idle)
    override val syncState: StateFlow<GtfsSyncState> = _syncState.asStateFlow()

    override fun clearError() {
        if (_syncState.value is GtfsSyncState.Error) {
            _syncState.value = GtfsSyncState.Idle
        }
    }

    override suspend fun syncGtfs(): Result<Unit> = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val tempZipFile = File(context.cacheDir, TEMP_ZIP_FILENAME)
            try {
                _syncState.value = GtfsSyncState.Downloading(progressPercent = null, bytesDownloaded = 0L)
                val resolvedSourceUrl = downloadArchiveToTempFile(tempZipFile)

                _syncState.value = GtfsSyncState.Importing(
                    stageLabel = tr(AppLanguageState.current, "Ukládání do databáze…", "Saving to database…"),
                    processedRows = 0
                )
                importZipTransactionally(tempZipFile, resolvedSourceUrl)

                _syncState.value = GtfsSyncState.Success(updatedAt = canaryClock.now())
                Result.success(Unit)
            } catch (e: Exception) {
                val (message, isNetwork) = mapExceptionToCzechMessage(e)
                _syncState.value = GtfsSyncState.Error(
                    message = message,
                    isNetworkError = isNetwork
                )
                Result.failure(e)
            } finally {
                tempZipFile.delete()
            }
        }
    }

    private fun downloadArchiveToTempFile(targetFile: File): String {
        var lastError: Exception? = null
        for (url in GTFS_MIRROR_URLS) {
            if (targetFile.exists()) {
                targetFile.delete()
            }
            try {
                downloadSingleUrl(url, targetFile)
                return url
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException(
            tr(AppLanguageState.current, "Nepodařilo se stáhnout jízdní řády TITSA.", "Failed to download TITSA timetables.")
        )
    }

    private fun downloadSingleUrl(url: String, targetFile: File) {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "DopravaTenerife-Android/1.0")
            .get()
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw HttpDownloadException(response.code)
            }
            val body = response.body ?: throw IOException(
                tr(AppLanguageState.current, "Prázdná odpověď serveru TITSA.", "Empty response from TITSA server.")
            )
            val totalBytes = body.contentLength()
            var downloaded = 0L
            var lastReportedPercent = -1

            BufferedInputStream(body.byteStream(), DOWNLOAD_BUFFER_BYTES).use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read

                        val percent = if (totalBytes > 0L) {
                            ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else {
                            null
                        }
                        if (percent == null || percent != lastReportedPercent) {
                            lastReportedPercent = percent ?: -1
                            _syncState.value = GtfsSyncState.Downloading(
                                progressPercent = percent,
                                bytesDownloaded = downloaded
                            )
                        }
                    }
                    output.flush()
                }
            }
        }
    }

    private suspend fun importZipTransactionally(zipFile: File, sourceUrl: String) {
        ZipFile(zipFile).use { zip ->
            val entries = findEntriesByName(zip)
            val missing = REQUIRED_GTFS_FILES.filterNot { entries.containsKey(it) }
            if (missing.isNotEmpty()) {
                throw InvalidGtfsArchiveException(
                    tr(
                        AppLanguageState.current,
                        "Stažený archiv GTFS neobsahuje povinné soubory: ${missing.joinToString()}",
                        "Downloaded GTFS archive is missing required files: ${missing.joinToString()}"
                    )
                )
            }

            val dao = database.gtfsDao()
            var totalProcessedRows = 0

            database.withTransaction {
                dao.clearStopTimes()
                dao.clearTrips()
                dao.clearRoutes()
                dao.clearStops()
                dao.clearCalendars()
                dao.clearCalendarDates()

                val stopsCount = streamEntryBatches(
                    zip = zip,
                    entry = entries.getValue("stops.txt"),
                    stageLabel = tr(AppLanguageState.current, "Ukládání zastávek do databáze…", "Saving stops to database…"),
                    startRowCount = totalProcessedRows,
                    mapper = { row ->
                        val stopId = row.get("stop_id") ?: return@streamEntryBatches null
                        val stopName = row.get("stop_name") ?: stopId
                        GtfsStopEntity(
                            stopId = stopId,
                            stopCode = row.get("stop_code"),
                            stopName = stopName,
                            stopLat = row.get("stop_lat")?.toDoubleOrNull(),
                            stopLon = row.get("stop_lon")?.toDoubleOrNull(),
                            locationType = row.get("location_type")?.toIntOrNull(),
                            parentStation = row.get("parent_station"),
                            platformCode = row.get("platform_code")
                        )
                    },
                    insertBatch = { batch -> dao.insertStops(batch) },
                    onProgress = { totalProcessedRows = it }
                )

                val routesCount = streamEntryBatches(
                    zip = zip,
                    entry = entries.getValue("routes.txt"),
                    stageLabel = tr(AppLanguageState.current, "Ukládání linek do databáze…", "Saving bus lines to database…"),
                    startRowCount = totalProcessedRows,
                    mapper = { row ->
                        val routeId = row.get("route_id") ?: return@streamEntryBatches null
                        val shortName = row.get("route_short_name") ?: row.get("route_long_name") ?: routeId
                        GtfsRouteEntity(
                            routeId = routeId,
                            routeShortName = shortName,
                            routeLongName = row.get("route_long_name") ?: shortName,
                            routeType = row.get("route_type")?.toIntOrNull() ?: 3,
                            routeColor = row.get("route_color"),
                            routeTextColor = row.get("route_text_color")
                        )
                    },
                    insertBatch = { batch -> dao.insertRoutes(batch) },
                    onProgress = { totalProcessedRows = it }
                )

                entries["calendar.txt"]?.let { calendarEntry ->
                    streamEntryBatches(
                        zip = zip,
                        entry = calendarEntry,
                        stageLabel = tr(AppLanguageState.current, "Ukládání kalendářů do databáze…", "Saving calendars to database…"),
                        startRowCount = totalProcessedRows,
                        mapper = { row ->
                            val serviceId = row.get("service_id") ?: return@streamEntryBatches null
                            val startDate = row.get("start_date") ?: return@streamEntryBatches null
                            val endDate = row.get("end_date") ?: return@streamEntryBatches null
                            GtfsCalendarEntity(
                                serviceId = serviceId,
                                monday = row.get("monday") == "1",
                                tuesday = row.get("tuesday") == "1",
                                wednesday = row.get("wednesday") == "1",
                                thursday = row.get("thursday") == "1",
                                friday = row.get("friday") == "1",
                                saturday = row.get("saturday") == "1",
                                sunday = row.get("sunday") == "1",
                                startDate = startDate,
                                endDate = endDate
                            )
                        },
                        insertBatch = { batch -> dao.insertCalendars(batch) },
                        onProgress = { totalProcessedRows = it }
                    )
                }

                entries["calendar_dates.txt"]?.let { calendarDatesEntry ->
                    streamEntryBatches(
                        zip = zip,
                        entry = calendarDatesEntry,
                        stageLabel = tr(AppLanguageState.current, "Ukládání výjimek kalendáře…", "Saving calendar exceptions…"),
                        startRowCount = totalProcessedRows,
                        mapper = { row ->
                            val serviceId = row.get("service_id") ?: return@streamEntryBatches null
                            val date = row.get("date") ?: return@streamEntryBatches null
                            val exceptionType = row.get("exception_type")?.toIntOrNull()
                                ?: return@streamEntryBatches null
                            GtfsCalendarDateEntity(
                                serviceId = serviceId,
                                date = date,
                                exceptionType = exceptionType
                            )
                        },
                        insertBatch = { batch -> dao.insertCalendarDates(batch) },
                        onProgress = { totalProcessedRows = it }
                    )
                }

                val tripsCount = streamEntryBatches(
                    zip = zip,
                    entry = entries.getValue("trips.txt"),
                    stageLabel = tr(AppLanguageState.current, "Ukládání spojů do databáze…", "Saving trips to database…"),
                    startRowCount = totalProcessedRows,
                    mapper = { row ->
                        val tripId = row.get("trip_id") ?: return@streamEntryBatches null
                        val routeId = row.get("route_id") ?: return@streamEntryBatches null
                        val serviceId = row.get("service_id") ?: return@streamEntryBatches null
                        GtfsTripEntity(
                            tripId = tripId,
                            routeId = routeId,
                            serviceId = serviceId,
                            tripHeadsign = row.get("trip_headsign"),
                            directionId = row.get("direction_id")?.toIntOrNull()
                        )
                    },
                    insertBatch = { batch -> dao.insertTrips(batch) },
                    onProgress = { totalProcessedRows = it }
                )

                val stopTimesCount = streamEntryBatches(
                    zip = zip,
                    entry = entries.getValue("stop_times.txt"),
                    stageLabel = tr(AppLanguageState.current, "Ukládání průjezdů do databáze…", "Saving stop times to database…"),
                    startRowCount = totalProcessedRows,
                    mapper = { row ->
                        val tripId = row.get("trip_id") ?: return@streamEntryBatches null
                        val stopId = row.get("stop_id") ?: return@streamEntryBatches null
                        val stopSequence = row.get("stop_sequence")?.toIntOrNull()
                            ?: return@streamEntryBatches null
                        val departureTime = row.get("departure_time")
                            ?: row.get("arrival_time")
                            ?: return@streamEntryBatches null
                        val arrivalTime = row.get("arrival_time") ?: departureTime
                        val departureSeconds = GtfsTimeParser.parseSecondsOrNull(departureTime)
                            ?: return@streamEntryBatches null
                        val arrivalSeconds = GtfsTimeParser.parseSecondsOrNull(arrivalTime)
                            ?: departureSeconds

                        GtfsStopTimeEntity(
                            tripId = tripId,
                            stopSequence = stopSequence,
                            arrivalTime = arrivalTime,
                            departureTime = departureTime,
                            arrivalSeconds = arrivalSeconds,
                            departureSeconds = departureSeconds,
                            stopId = stopId,
                            pickupType = row.get("pickup_type")?.toIntOrNull() ?: 0,
                            dropOffType = row.get("drop_off_type")?.toIntOrNull() ?: 0
                        )
                    },
                    insertBatch = { batch -> dao.insertStopTimes(batch) },
                    onProgress = { totalProcessedRows = it }
                )

                dao.upsertMetadata(
                    GtfsMetadataEntity(
                        lastUpdatedEpochMillis = canaryClock.now().toInstant().toEpochMilli(),
                        sourceUrl = sourceUrl,
                        stopsCount = stopsCount,
                        routesCount = routesCount,
                        tripsCount = tripsCount,
                        stopTimesCount = stopTimesCount
                    )
                )
            }
        }
    }

    private suspend fun <T> streamEntryBatches(
        zip: ZipFile,
        entry: ZipEntry,
        stageLabel: String,
        startRowCount: Int,
        mapper: (GtfsCsvParser.CsvRow) -> T?,
        insertBatch: suspend (List<T>) -> Unit,
        onProgress: (Int) -> Unit
    ): Int {
        val batch = ArrayList<T>(BATCH_SIZE)
        var insertedInEntry = 0
        var totalRows = startRowCount

        var lastReportedRows = startRowCount

        BufferedReader(
            InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8),
            CSV_BUFFER_BYTES
        ).use { reader ->
            GtfsCsvParser.stream(reader) { row ->
                val entity = mapper(row) ?: return@stream
                batch.add(entity)
                insertedInEntry++
                totalRows++
                if (batch.size >= BATCH_SIZE) {
                    insertBatch(batch)
                    batch.clear()
                    if (totalRows - lastReportedRows >= PROGRESS_ROW_STEP) {
                        lastReportedRows = totalRows
                        _syncState.value = GtfsSyncState.Importing(
                            stageLabel = stageLabel,
                            processedRows = totalRows
                        )
                    }
                }
            }
            if (batch.isNotEmpty()) {
                insertBatch(batch)
                batch.clear()
            }
        }

        onProgress(totalRows)
        _syncState.value = GtfsSyncState.Importing(
            stageLabel = stageLabel,
            processedRows = totalRows
        )
        return insertedInEntry
    }

    private fun findEntriesByName(zip: ZipFile): Map<String, ZipEntry> {
        val result = HashMap<String, ZipEntry>()
        val enumeration = zip.entries()
        while (enumeration.hasMoreElements()) {
            val entry = enumeration.nextElement()
            if (!entry.isDirectory) {
                val fileName = entry.name.substringAfterLast('/').lowercase()
                result[fileName] = entry
            }
        }
        return result
    }

    private fun mapExceptionToCzechMessage(error: Exception): Pair<String, Boolean> {
        val lang = AppLanguageState.current
        return when (error) {
            is UnknownHostException -> {
                tr(
                    lang,
                    "Zařízení je offline nebo se nepodařilo kontaktovat servery jízdních řádů.",
                    "Device is offline or timetable servers could not be reached."
                ) to true
            }
            is SocketTimeoutException -> {
                tr(
                    lang,
                    "Vypršel časový limit při stahování jízdních řádů TITSA.",
                    "Timed out while downloading TITSA timetables."
                ) to true
            }
            is HttpDownloadException -> {
                tr(
                    lang,
                    "Server TITSA vrátil chybu HTTP ${error.code}. Zkuste to později.",
                    "TITSA server returned HTTP ${error.code}. Please try again later."
                ) to true
            }
            is InvalidGtfsArchiveException -> {
                (error.message ?: tr(lang, "Stažený GTFS archiv má neplatnou strukturu.", "Downloaded GTFS archive has an invalid structure.")) to false
            }
            is IOException -> {
                tr(
                    lang,
                    "Chyba sítě nebo zápisu při stahování jízdních řádů TITSA.",
                    "Network or write error while downloading TITSA timetables."
                ) to true
            }
            else -> {
                val unknown = tr(lang, "neznámá chyba", "unknown error")
                tr(
                    lang,
                    "Nepodařilo se zpracovat jízdní řády TITSA: ${error.localizedMessage ?: unknown}.",
                    "Failed to process TITSA timetables: ${error.localizedMessage ?: unknown}."
                ) to false
            }
        }
    }

    private class HttpDownloadException(val code: Int) : IOException("HTTP $code")
    private class InvalidGtfsArchiveException(message: String) : IllegalStateException(message)

    companion object {
        const val CABILDO_GTFS_URL =
            "https://datos.tenerife.es/ckan/dataset/36c2e26f-0d18-4b5a-b214-1636168e0765/resource/9f291323-8b78-453a-9008-4f0e3bfb3ce3/download/fichero-zip-de-google-transit.zip"
        const val TITSA_GTFS_URL = "https://www.titsa.com/Google_transit.zip"
        private val GTFS_MIRROR_URLS = listOf(
            CABILDO_GTFS_URL,
            TITSA_GTFS_URL
        )
        private const val TEMP_ZIP_FILENAME = "titsa_gtfs_tmp.zip"
        private const val BATCH_SIZE = 5000
        private const val PROGRESS_ROW_STEP = 10_000
        private const val DOWNLOAD_BUFFER_BYTES = 64 * 1024
        private const val CSV_BUFFER_BYTES = 64 * 1024
        private val REQUIRED_GTFS_FILES = listOf(
            "stops.txt",
            "routes.txt",
            "trips.txt",
            "stop_times.txt"
        )
    }
}
