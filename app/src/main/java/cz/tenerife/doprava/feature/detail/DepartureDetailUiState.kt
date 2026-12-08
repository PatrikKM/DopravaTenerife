package cz.tenerife.doprava.feature.detail

import cz.tenerife.doprava.core.model.DepartureDetail
import java.time.ZonedDateTime

sealed interface DepartureDetailUiState {
    data object Loading : DepartureDetailUiState

    data class Success(
        val detail: DepartureDetail,
        val currentCanaryTime: ZonedDateTime
    ) : DepartureDetailUiState

    data class Empty(
        val message: String
    ) : DepartureDetailUiState

    data class Error(
        val message: String
    ) : DepartureDetailUiState
}
