package cz.tenerife.doprava.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cz.tenerife.doprava.core.di.AppContainer
import cz.tenerife.doprava.core.i18n.AppLanguage
import cz.tenerife.doprava.core.i18n.AppLanguageState
import cz.tenerife.doprava.core.i18n.LocalAppLanguage
import cz.tenerife.doprava.core.i18n.LocalSetAppLanguage
import cz.tenerife.doprava.core.i18n.LocalToggleAppLanguage
import cz.tenerife.doprava.core.model.StationConfig
import cz.tenerife.doprava.feature.board.DepartureBoardRoute
import cz.tenerife.doprava.feature.board.DepartureBoardViewModel
import cz.tenerife.doprava.feature.detail.DepartureDetailRoute
import cz.tenerife.doprava.feature.detail.DepartureDetailViewModel
import cz.tenerife.doprava.feature.help.HelpScreen
import cz.tenerife.doprava.feature.lines.TitsaLinesRoute
import cz.tenerife.doprava.feature.lines.TitsaLinesViewModel
import cz.tenerife.doprava.feature.nearby.NearbyStopsRoute
import cz.tenerife.doprava.feature.nearby.NearbyStopsViewModel
import cz.tenerife.doprava.feature.planner.RoutePlannerRoute
import cz.tenerife.doprava.feature.planner.RoutePlannerViewModel
import cz.tenerife.doprava.feature.settings.SettingsRoute
import cz.tenerife.doprava.feature.settings.SettingsViewModel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun AppNavHost(
    appContainer: AppContainer,
    onExitApp: () -> Unit = {},
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val persistedLanguage by remember(appContainer) {
        appContainer.userPreferencesRepository.settingsFlow
            .map { it.language }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = AppLanguageState.current)

    var activeLanguage by remember { mutableStateOf(persistedLanguage) }
    LaunchedEffect(persistedLanguage) {
        activeLanguage = persistedLanguage
        AppLanguageState.current = persistedLanguage
    }

    val coroutineScope = rememberCoroutineScope()
    val setLanguage: (AppLanguage) -> Unit = { next ->
        activeLanguage = next
        AppLanguageState.current = next
        coroutineScope.launch {
            appContainer.userPreferencesRepository.setAppLanguage(next)
        }
    }
    val toggleLanguage: () -> Unit = {
        setLanguage(activeLanguage.toggled())
    }

    CompositionLocalProvider(
        LocalAppLanguage provides activeLanguage,
        LocalToggleAppLanguage provides toggleLanguage,
        LocalSetAppLanguage provides setLanguage
    ) {
        NavHost(
            navController = navController,
            startDestination = DepartureBoardDestination,
            modifier = modifier
        ) {
        composable<DepartureBoardDestination> { backStackEntry ->
            val boardViewModel: DepartureBoardViewModel = viewModel(
                factory = DepartureBoardViewModel.factory(
                    stationRegistry = appContainer.stationRegistry,
                    departureRepository = appContainer.departureRepository,
                    canaryClock = appContainer.canaryClock,
                    gtfsSyncController = appContainer.gtfsSyncController,
                    userPreferencesRepository = appContainer.userPreferencesRepository,
                    gtfsDao = appContainer.gtfsDatabase.gtfsDao()
                )
            )
            val openStationId by backStackEntry.savedStateHandle
                .getStateFlow<String?>("open_station_id", null)
                .collectAsStateWithLifecycle()

            LaunchedEffect(openStationId) {
                val targetId = openStationId
                if (targetId != null) {
                    boardViewModel.onSelectStation(targetId)
                    backStackEntry.savedStateHandle["open_station_id"] = null
                }
            }

            DepartureBoardRoute(
                viewModel = boardViewModel,
                onDepartureClick = { stationId, departureId ->
                    navController.navigate(
                        DepartureDetailDestination(
                            stationId = stationId,
                            departureId = departureId
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onSettingsClick = {
                    navController.navigate(SettingsDestination) {
                        launchSingleTop = true
                    }
                },
                onTitsaLinesClick = {
                    navController.navigate(TitsaLinesDestination) {
                        launchSingleTop = true
                    }
                },
                onNearbyClick = {
                    navController.navigate(NearbyStopsDestination) {
                        launchSingleTop = true
                    }
                },
                onHelpClick = {
                    navController.navigate(HelpDestination) {
                        launchSingleTop = true
                    }
                },
                onRoutePlannerClick = { originStationId ->
                    navController.navigate(
                        RoutePlannerDestination(initialOriginStationId = originStationId)
                    ) {
                        launchSingleTop = true
                    }
                },
                onExitApp = onExitApp
            )
        }

        composable<DepartureDetailDestination> { backStackEntry ->
            val route = backStackEntry.toRoute<DepartureDetailDestination>()
            val detailViewModel: DepartureDetailViewModel = viewModel(
                key = "detail_${route.stationId}_${route.departureId}",
                factory = DepartureDetailViewModel.factory(
                    stationId = route.stationId,
                    departureId = route.departureId,
                    stationRegistry = appContainer.stationRegistry,
                    departureRepository = appContainer.departureRepository,
                    canaryClock = appContainer.canaryClock,
                    userPreferencesRepository = appContainer.userPreferencesRepository
                )
            )
            DepartureDetailRoute(
                viewModel = detailViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable<SettingsDestination> {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.factory(
                    gtfsDao = appContainer.gtfsDatabase.gtfsDao(),
                    gtfsSyncController = appContainer.gtfsSyncController,
                    userPreferencesRepository = appContainer.userPreferencesRepository,
                    gtfsBackgroundScheduler = appContainer.gtfsBackgroundScheduler,
                    canaryClock = appContainer.canaryClock
                )
            )
            SettingsRoute(
                viewModel = settingsViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable<TitsaLinesDestination> {
            val linesViewModel: TitsaLinesViewModel = viewModel(
                factory = TitsaLinesViewModel.factory(
                    gtfsDao = appContainer.gtfsDatabase.gtfsDao()
                )
            )
            TitsaLinesRoute(
                viewModel = linesViewModel,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable<HelpDestination> {
            HelpScreen(
                onBackClick = { navController.popBackStack() }
            )
        }

        composable<NearbyStopsDestination> {
            val nearbyViewModel: NearbyStopsViewModel = viewModel(
                factory = NearbyStopsViewModel.factory(
                    deviceLocationProvider = appContainer.deviceLocationProvider,
                    gtfsDao = appContainer.gtfsDatabase.gtfsDao(),
                    userPreferencesRepository = appContainer.userPreferencesRepository
                )
            )
            NearbyStopsRoute(
                viewModel = nearbyViewModel,
                onBackClick = { navController.popBackStack() },
                onOpenStopOnBoard = { stop ->
                    val existing = appContainer.stationRegistry.getStations().firstOrNull { station ->
                        station.id == stop.primaryStopId ||
                            station.titsaStopIds.any { id -> id in stop.allStopIds || id in stop.allStopCodes }
                    }
                    val targetStationId = if (existing != null) {
                        existing.id
                    } else {
                        val allCodes = (stop.allStopIds + stop.allStopCodes).distinct()
                        val stationId = "nearby_${stop.primaryStopId}"
                        appContainer.stationRegistry.registerAdHocStation(
                            StationConfig(
                                id = stationId,
                                city = "Nejbližší zastávka",
                                stationName = stop.name,
                                titsaStopIds = allCodes,
                                subtitle = if (stop.isBidirectional) {
                                    "TITSA ${stop.allStopCodes.joinToString()} · Oba směry"
                                } else {
                                    "TITSA ${stop.stopCode} · Nejbližší zastávka"
                                },
                                isCustom = true
                            )
                        )
                        stationId
                    }
                    navController.previousBackStackEntry?.savedStateHandle?.set(
                        "open_station_id",
                        targetStationId
                    )
                    navController.popBackStack()
                }
            )
        }

        composable<RoutePlannerDestination> { backStackEntry ->
            val route = backStackEntry.toRoute<RoutePlannerDestination>()
            val plannerViewModel: RoutePlannerViewModel = viewModel(
                key = "planner_${route.initialOriginStationId ?: "default"}",
                factory = RoutePlannerViewModel.factory(
                    routePlannerRepository = appContainer.routePlannerRepository,
                    gtfsDao = appContainer.gtfsDatabase.gtfsDao(),
                    gtfsSyncController = appContainer.gtfsSyncController,
                    userPreferencesRepository = appContainer.userPreferencesRepository,
                    canaryClock = appContainer.canaryClock,
                    initialOriginStationId = route.initialOriginStationId
                )
            )
            RoutePlannerRoute(
                viewModel = plannerViewModel,
                onBackClick = { navController.popBackStack() },
                onOpenTripDetail = { leg ->
                    val targetStationId = resolveOrRegisterPlannerStation(
                        appContainer = appContainer,
                        stopId = leg.boardingStopId,
                        stopCode = leg.boardingStopCode,
                        stopName = leg.boardingStopName
                    )
                    navController.navigate(
                        DepartureDetailDestination(
                            stationId = targetStationId,
                            departureId = leg.departureId
                        )
                    ) {
                        launchSingleTop = true
                    }
                },
                onOpenStopBoard = { stopId, stopCode, stopName ->
                    val targetStationId = resolveOrRegisterPlannerStation(
                        appContainer = appContainer,
                        stopId = stopId,
                        stopCode = stopCode,
                        stopName = stopName
                    )
                    runCatching {
                        navController.getBackStackEntry<DepartureBoardDestination>()
                    }.getOrNull()?.savedStateHandle?.set("open_station_id", targetStationId)
                    navController.popBackStack<DepartureBoardDestination>(inclusive = false)
                }
            )
        }
    }
    }
}

private fun resolveOrRegisterPlannerStation(
    appContainer: AppContainer,
    stopId: String,
    stopCode: String,
    stopName: String
): String {
    val existing = appContainer.stationRegistry.getStations().firstOrNull { station ->
        station.id == stopId ||
            stopId in station.titsaStopIds ||
            stopCode in station.titsaStopIds
    }
    if (existing != null) return existing.id

    val stationId = "planner_$stopId"
    appContainer.stationRegistry.registerAdHocStation(
        StationConfig(
            id = stationId,
            city = "Plánovač trasy",
            stationName = stopName,
            titsaStopIds = listOf(stopId, stopCode).distinct(),
            subtitle = "TITSA $stopCode · Plánovač trasy",
            isCustom = true
        )
    )
    return stationId
}
