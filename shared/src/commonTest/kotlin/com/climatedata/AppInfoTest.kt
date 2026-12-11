package com.climatedata

import com.climatedata.bootstrap.AppGraph
import com.climatedata.data.repository.LocalAppInfoRepository
import com.climatedata.domain.model.AppInfo
import com.climatedata.domain.repository.AppInfoRepository
import com.climatedata.domain.usecase.GetAppInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AppInfoTest {
    @Test fun useCaseDelegatesToContract() {
        var calls = 0
        val expected = AppInfo("Test", "Descrizione")
        val repository = object : AppInfoRepository {
            override fun getInfo(): AppInfo { calls++; return expected }
        }
        assertEquals(expected, GetAppInfo(repository).execute())
        assertEquals(1, calls)
    }

    @Test fun localRepositoryIsDeterministic() {
        val repository = LocalAppInfoRepository()
        assertEquals(repository.getInfo(), repository.getInfo())
        assertEquals("ClimateData", repository.getInfo().name)
        assertTrue(repository.getInfo().summary.isNotBlank())
    }

    @Test fun graphExposesWorkingUseCase() {
        assertEquals(LocalAppInfoRepository().getInfo(), AppGraph().getAppInfo.execute())
    }
}
