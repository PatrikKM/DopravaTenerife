package cz.tenerife.doprava.data.gtfs

import kotlinx.coroutines.flow.StateFlow
import java.time.ZonedDateTime

sealed interface GtfsSyncState {
    data object Idle : GtfsSyncState

    data class Downloading(
        val progressPercent: Int?,
        val bytesDownloaded: Long
    ) : GtfsSyncState

    data class Importing(
        val stageLabel: String,
        val processedRows: Int
    ) : GtfsSyncState

    data class Success(
        val updatedAt: ZonedDateTime
    ) : GtfsSyncState

    data class Error(
        val message: String,
        val isNetworkError: Boolean
    ) : GtfsSyncState
}

/**
 * Abstraction for triggering and observing GTFS timetable synchronization.
 */
interface GtfsSyncController {
    val syncState: StateFlow<GtfsSyncState>
    suspend fun syncGtfs(): Result<Unit>
    fun clearError()
}
