package com.climatedata.android.presentation

import androidx.lifecycle.ViewModel
import androidx.annotation.MainThread
import com.climatedata.domain.usecase.GetAppInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HomeViewModel(private val getAppInfo: GetAppInfo) : ViewModel() {
    private val mutableState = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = mutableState.asStateFlow()

    init { onIntent(HomeIntent.Initialize) }

    // Intent processing is synchronous on the main thread: no artificial loading/job/effect.
    @MainThread
    fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.Initialize -> {
                if (mutableState.value.info != null) return
                val message = HomeMessage.InfoLoaded(getAppInfo.execute())
                mutableState.value = HomeReducer.reduce(mutableState.value, message)
            }
        }
    }
}
