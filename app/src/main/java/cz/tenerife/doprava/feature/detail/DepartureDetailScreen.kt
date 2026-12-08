package cz.tenerife.doprava.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cz.tenerife.doprava.core.ui.components.BoardEmptyView
import cz.tenerife.doprava.core.ui.components.BoardErrorView
import cz.tenerife.doprava.core.ui.components.BoardLoadingView
import cz.tenerife.doprava.core.ui.theme.BoardBackground
import cz.tenerife.doprava.core.ui.theme.BoardDivider
import cz.tenerife.doprava.core.ui.theme.BoardSurface
import cz.tenerife.doprava.core.ui.theme.BoardTextMuted
import cz.tenerife.doprava.core.ui.theme.BoardTextPrimary
import cz.tenerife.doprava.core.ui.theme.LedAmber
import cz.tenerife.doprava.feature.detail.components.DetailHeaderCard
import cz.tenerife.doprava.feature.detail.components.RouteTimelineSection
import cz.tenerife.doprava.feature.detail.components.UpcomingDeparturesSection

@Composable
fun DepartureDetailRoute(
    viewModel: DepartureDetailViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    DepartureDetailScreen(
        uiState = uiState,
        onBackClick = onBackClick,
        onRetryClick = viewModel::loadDetail,
        onToggleFavoriteClick = viewModel::onToggleFavoriteLine,
        onSelectUpcomingTrip = viewModel::onSelectUpcomingTrip,
        onResetToOriginalTrip = viewModel::onSelectOriginalTrip
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DepartureDetailScreen(
    uiState: DepartureDetailUiState,
    onBackClick: () -> Unit,
    onRetryClick: () -> Unit,
    onToggleFavoriteClick: () -> Unit = {},
    onSelectUpcomingTrip: (String) -> Unit,
    onResetToOriginalTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val topBarTitle = when (uiState) {
        is DepartureDetailUiState.Success -> "Linka ${uiState.detail.departure.lineNumber}"
        else -> "Detail spoje"
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(BoardBackground),
        containerColor = BoardBackground,
        topBar = {
            Box {
                TopAppBar(
                    title = {
                        Text(
                            text = topBarTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = BoardTextPrimary
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Zpět na tabuli",
                                tint = BoardTextPrimary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = BoardSurface,
                        titleContentColor = BoardTextPrimary
                    )
                )
                HorizontalDivider(
                    color = BoardDivider,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState) {
                is DepartureDetailUiState.Loading -> {
                    BoardLoadingView(message = "Načítám detail spoje…")
                }

                is DepartureDetailUiState.Empty -> {
                    BoardEmptyView(
                        title = "Spoj nebyl nalezen",
                        message = uiState.message,
                        actionLabel = "Zpět na tabuli",
                        onActionClick = onBackClick
                    )
                }

                is DepartureDetailUiState.Error -> {
                    BoardErrorView(
                        message = uiState.message,
                        onRetry = onRetryClick
                    )
                }

                is DepartureDetailUiState.Success -> {
                    val detail = uiState.detail
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 14.dp,
                            bottom = 28.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        item(key = "header") {
                            DetailHeaderCard(
                                detail = detail,
                                currentCanaryTime = uiState.currentCanaryTime,
                                headerActions = {
                                    IconButton(onClick = onToggleFavoriteClick) {
                                        Icon(
                                            imageVector = if (detail.departure.isFavorite) {
                                                Icons.Filled.Star
                                            } else {
                                                Icons.Outlined.StarOutline
                                            },
                                            contentDescription = if (detail.departure.isFavorite) {
                                                "Odebrat linku z oblíbených"
                                            } else {
                                                "Přidat linku do oblíbených"
                                            },
                                            tint = if (detail.departure.isFavorite) LedAmber else BoardTextMuted
                                        )
                                    }
                                }
                            )
                        }

                        item(key = "timeline") {
                            RouteTimelineSection(
                                activeTripId = detail.activeTripId,
                                stops = detail.activeStops,
                                lineColorHex = detail.departure.lineColorHex,
                                delayMinutes = detail.activeDelayMinutes
                            )
                        }

                        item(key = "upcoming") {
                            UpcomingDeparturesSection(
                                lineNumber = detail.departure.lineNumber,
                                upcomingTrips = detail.upcomingTrips,
                                activeTripId = detail.activeTripId,
                                isShowingOriginalTrip = detail.isShowingOriginalTrip,
                                isLastTripOfDay = detail.isLastTripOfDay,
                                currentCanaryTime = uiState.currentCanaryTime,
                                onSelectTrip = onSelectUpcomingTrip,
                                onResetToOriginalTrip = onResetToOriginalTrip
                            )
                        }
                    }
                }
            }
        }
    }
}
