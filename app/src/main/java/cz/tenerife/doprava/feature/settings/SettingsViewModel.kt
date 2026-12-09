package cz.tenerife.doprava.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.tr
import cz.tenerife.doprava.core.model.AppSettings
import cz.tenerife.doprava.core.model.LiveRefreshInterval
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.gtfs.GtfsSyncController
import cz.tenerife.doprava.data.gtfs.GtfsSyncState
import cz.tenerife.doprava.data.local.gtfs.GtfsDao
import cz.tenerife.doprava.data.local.gtfs.GtfsMetadataEntity
import cz.tenerife.doprava.data.work.GtfsBackgroundScheduler
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZonedDateTime

class SettingsViewModel(
    gtfsDao: GtfsDao,
    private val gtfsSyncController: GtfsSyncController,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val gtfsBackgroundScheduler: GtfsBackgroundScheduler,
    private val canaryClock: CanaryClock,
    coroutineScopeOverride: CoroutineScope? = null
) : ViewModel() {

    private val activeScope: CoroutineScope = coroutineScopeOverride ?: viewModelScope

    private val _errorEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errorEvents: SharedFlow<String> = _errorEvents.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        gtfsDao.observeMetadata(),
        gtfsSyncController.syncState,
        userPreferencesRepository.settingsFlow
    ) { metadata: GtfsMetadataEntity?, syncState: GtfsSyncState, settings: AppSettings ->
        val updatedAtText = metadata?.lastUpdatedEpochMillis?.let { millis ->
            ZonedDateTime.ofInstant(Instant.ofEpochMilli(millis), canaryClock.zoneId)
                .format(SystemCanaryClock.DATE_TIME_FORMATTER)
        }
        SettingsUiState(
            hasGtfsData = metadata != null,
            gtfsLastUpdatedFormatted = updatedAtText,
            stopsCount = metadata?.stopsCount ?: 0,
            routesCount = metadata?.routesCount ?: 0,
            tripsCount = metadata?.tripsCount ?: 0,
            stopTimesCount = metadata?.stopTimesCount ?: 0,
            gtfsSyncState = syncState,
            autoGtfsWifiSyncEnabled = settings.autoGtfsWifiSyncEnabled,
            liveRefreshInterval = settings.liveRefreshInterval,
            customStations = settings.customStations
        )
    }.stateIn(
        scope = activeScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState()
    )

    fun onSyncGtfsNow() {
        val currentSync = uiState.value.gtfsSyncState
        if (currentSync is GtfsSyncState.Downloading || currentSync is GtfsSyncState.Importing) return

        activeScope.launch {
            val result = gtfsSyncController.syncGtfs()
            if (result.isFailure) {
                val syncState = gtfsSyncController.syncState.value
                val message = if (syncState is GtfsSyncState.Error) {
                    syncState.message
                } else {
                    tr(
                        AppLanguageState.current,
                        "Nepodařilo se aktualizovat jízdní řády TITSA.",
                        "Failed to update TITSA timetables."
                    )
                }
                _errorEvents.emit(message)
            }
        }
    }

    fun onToggleAutoGtfsWifiSync(enabled: Boolean) {
        activeScope.launch {
            userPreferencesRepository.setAutoGtfsWifiSyncEnabled(enabled)
            gtfsBackgroundScheduler.syncSchedule(enabled)
        }
    }

    fun onSelectLiveRefreshInterval(interval: LiveRefreshInterval) {
        activeScope.launch {
            userPreferencesRepository.setLiveRefreshInterval(interval)
        }
    }

    fun onRemoveCustomStation(stationId: String) {
        activeScope.launch {
            userPreferencesRepository.removeCustomStation(stationId)
        }
    }

    fun onDismissSyncError() {
        gtfsSyncController.clearError()
    }

    companion object {
        fun factory(
            gtfsDao: GtfsDao,
            gtfsSyncController: GtfsSyncController,
            userPreferencesRepository: UserPreferencesRepository,
            gtfsBackgroundScheduler: GtfsBackgroundScheduler,
            canaryClock: CanaryClock
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(
                    gtfsDao = gtfsDao,
                    gtfsSyncController = gtfsSyncController,
                    userPreferencesRepository = userPreferencesRepository,
                    gtfsBackgroundScheduler = gtfsBackgroundScheduler,
                    canaryClock = canaryClock
                ) as T
            }
        }
    }
}
