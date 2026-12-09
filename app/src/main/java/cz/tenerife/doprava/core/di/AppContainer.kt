package cz.tenerife.doprava.core.di

import android.content.Context
import cz.tenerife.doprava.core.time.CanaryClock
import cz.tenerife.doprava.core.time.SystemCanaryClock
import cz.tenerife.doprava.data.gtfs.GtfsSyncController
import cz.tenerife.doprava.data.gtfs.GtfsSyncManager
import cz.tenerife.doprava.data.local.gtfs.GtfsDatabase
import cz.tenerife.doprava.data.location.AndroidDeviceLocationProvider
import cz.tenerife.doprava.data.location.DeviceLocationProvider
import cz.tenerife.doprava.data.preferences.DataStoreUserPreferencesRepository
import cz.tenerife.doprava.data.remote.TitsaLiveDataSource
import cz.tenerife.doprava.data.remote.TitsaLiveScraper
import cz.tenerife.doprava.data.repository.AdaptiveDepartureRepository
import cz.tenerife.doprava.data.repository.GtfsDepartureRepository
import cz.tenerife.doprava.data.repository.HybridDepartureRepository
import cz.tenerife.doprava.data.repository.MockDepartureRepository
import cz.tenerife.doprava.data.work.GtfsBackgroundScheduler
import cz.tenerife.doprava.data.work.WorkManagerGtfsScheduler
import cz.tenerife.doprava.domain.repository.DepartureRepository
import cz.tenerife.doprava.domain.repository.UserPreferencesRepository
import cz.tenerife.doprava.domain.station.DefaultStationRegistry
import cz.tenerife.doprava.domain.station.DynamicStationRegistry
import cz.tenerife.doprava.domain.station.StationRegistry
import cz.tenerife.doprava.feature.planner.GtfsRoutePlannerRepository
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Lightweight dependency container decoupled from UI frameworks.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val canaryClock: CanaryClock by lazy { SystemCanaryClock() }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        DataStoreUserPreferencesRepository(appContext)
    }

    val stationRegistry: StationRegistry by lazy {
        DynamicStationRegistry(
            builtInRegistry = DefaultStationRegistry(),
            userPreferencesRepository = userPreferencesRepository
        )
    }

    val gtfsDatabase: GtfsDatabase by lazy { GtfsDatabase.create(appContext) }

    val gtfsBackgroundScheduler: GtfsBackgroundScheduler by lazy {
        WorkManagerGtfsScheduler(appContext)
    }

    val deviceLocationProvider: DeviceLocationProvider by lazy {
        AndroidDeviceLocationProvider(appContext)
    }

    private val gtfsOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    private val liveOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    val gtfsSyncController: GtfsSyncController by lazy {
        GtfsSyncManager(
            context = appContext,
            database = gtfsDatabase,
            okHttpClient = gtfsOkHttpClient,
            canaryClock = canaryClock
        )
    }

    private val titsaLiveDataSource: TitsaLiveDataSource by lazy {
        TitsaLiveScraper(
            okHttpClient = liveOkHttpClient,
            canaryClock = canaryClock
        )
    }

    private val gtfsRepository: GtfsDepartureRepository by lazy {
        GtfsDepartureRepository(
            gtfsDao = gtfsDatabase.gtfsDao(),
            stationRegistry = stationRegistry,
            canaryClock = canaryClock
        )
    }

    private val hybridRepository: HybridDepartureRepository by lazy {
        HybridDepartureRepository(
            gtfsRepository = gtfsRepository,
            liveDataSource = titsaLiveDataSource,
            stationRegistry = stationRegistry
        )
    }

    private val mockRepository: MockDepartureRepository by lazy {
        MockDepartureRepository(
            stationRegistry = stationRegistry,
            canaryClock = canaryClock
        )
    }

    val adaptiveDepartureRepository: AdaptiveDepartureRepository by lazy {
        AdaptiveDepartureRepository(
            gtfsDao = gtfsDatabase.gtfsDao(),
            hybridRepository = hybridRepository,
            mockRepository = mockRepository
        )
    }

    val departureRepository: DepartureRepository
        get() = adaptiveDepartureRepository

    val routePlannerRepository: GtfsRoutePlannerRepository by lazy {
        GtfsRoutePlannerRepository(
            routePlannerDao = gtfsDatabase.routePlannerDao(),
            gtfsDao = gtfsDatabase.gtfsDao(),
            stationRegistry = stationRegistry,
            canaryClock = canaryClock
        )
    }
}
