package cz.tenerife.doprava

import android.app.Application
import cz.tenerife.doprava.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DopravaTenerifeApp : Application() {
    val appContainer: AppContainer by lazy { AppContainer(this) }
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            val settings = appContainer.userPreferencesRepository.settingsFlow.first()
            appContainer.gtfsBackgroundScheduler.syncSchedule(settings.autoGtfsWifiSyncEnabled)
        }
    }
}
