package com.climatedata.android.presentation

import com.climatedata.domain.model.AppInfo
import com.climatedata.domain.repository.AppInfoRepository
import com.climatedata.domain.usecase.GetAppInfo
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeViewModelTest {
    @Test fun exposesDomainResult() {
        val expected = AppInfo("Test", "Descrizione")
        val repository = object : AppInfoRepository {
            override fun getInfo() = expected
        }
        assertEquals(expected, HomeViewModel(GetAppInfo(repository)).state.value.info)
    }
}
