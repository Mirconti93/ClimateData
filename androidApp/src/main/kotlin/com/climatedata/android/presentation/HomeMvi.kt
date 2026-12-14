package com.climatedata.android.presentation

import com.climatedata.domain.model.AppInfo

sealed interface HomeIntent { data object Initialize : HomeIntent }
data class HomeUiState(val info: AppInfo? = null)
internal sealed interface HomeMessage { data class InfoLoaded(val info: AppInfo) : HomeMessage }

internal object HomeReducer {
    fun reduce(state: HomeUiState, message: HomeMessage): HomeUiState = when (message) {
        is HomeMessage.InfoLoaded -> state.copy(info = message.info)
    }
}
