package cz.tenerife.doprava.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cz.tenerife.doprava.core.di.AppContainer
import cz.tenerife.doprava.feature.board.DepartureBoardRoute
import cz.tenerife.doprava.feature.board.DepartureBoardViewModel
import cz.tenerife.doprava.feature.detail.DepartureDetailRoute
import cz.tenerife.doprava.feature.detail.DepartureDetailViewModel
import cz.tenerife.doprava.feature.help.HelpScreen
import cz.tenerife.doprava.feature.lines.TitsaLinesRoute
import cz.tenerife.doprava.feature.lines.TitsaLinesViewModel
import cz.tenerife.doprava.feature.settings.SettingsRoute
import cz.tenerife.doprava.feature.settings.SettingsViewModel

@Composable
fun AppNavHost(
    appContainer: AppContainer,
    onExitApp: () -> Unit = {},
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = DepartureBoardDestination,
        modifier = modifier
    ) {
        composable<DepartureBoardDestination> {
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
                onHelpClick = {
                    navController.navigate(HelpDestination) {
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
    }
}
