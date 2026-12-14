package com.climatedata.android.presentation

import com.climatedata.domain.model.AppInfo
import com.climatedata.domain.repository.AppInfoRepository
import com.climatedata.domain.usecase.GetAppInfo
import kotlin.test.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.*

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class HomeMviTest {
    @Test fun reducerIsPureAndDoesNotChangePreviousState() {
        val before = HomeUiState()
        val message = HomeMessage.InfoLoaded(AppInfo("Test", "Summary"))
        assertEquals(HomeUiState(message.info), HomeReducer.reduce(before, message))
        assertEquals(HomeReducer.reduce(before, message), HomeReducer.reduce(before, message))
        assertNull(before.info)
    }

    @Test fun initialIntentLoadsOnceWithoutKoinAndRepeatedIntentIsIdempotent() {
        var calls = 0
        val info = AppInfo("Test", "Summary")
        val repository = object : AppInfoRepository {
            override fun getInfo(): AppInfo { calls++; return info }
        }
        val model = HomeViewModel(GetAppInfo(repository))
        assertEquals(HomeUiState(info), model.state.value)
        repeat(10) { model.onIntent(HomeIntent.Initialize) }
        assertEquals(1, calls)
        assertEquals(HomeUiState(info), model.state.value)
    }

    @Test fun stateIsReadOnlyAndEmitsInitializedValueToACollector() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val info = AppInfo("Test", "Summary")
            val model = HomeViewModel(GetAppInfo(object : AppInfoRepository { override fun getInfo() = info }))
            assertEquals(info, model.state.value.info)
            assertFalse(model.state is kotlinx.coroutines.flow.MutableStateFlow<*>)
            assertEquals(model.state.value, model.state.first())
        } finally { Dispatchers.resetMain() }
    }
}
