package com.climatedata.android.di

import com.climatedata.android.presentation.HomeViewModel
import com.climatedata.bootstrap.AppGraph
import com.climatedata.domain.model.AppInfo
import com.climatedata.domain.repository.AppInfoRepository
import com.climatedata.domain.usecase.GetAppInfo
import kotlin.test.*
import org.koin.core.context.GlobalContext
import org.koin.core.error.InstanceCreationException
import org.koin.core.error.NoDefinitionFoundException
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import org.koin.dsl.onClose

class AndroidKoinGraphTest {
    @Test fun productionGraphResolvesCaseAndViewModelWithApplicationScopedGraph() {
        val app = koinApplication { modules(androidModule()) }
        try {
            val graph = app.koin.get<AppGraph>()
            assertSame(graph, app.koin.get<AppGraph>())
            assertSame(graph.getAppInfo, app.koin.get<GetAppInfo>())
            val first = app.koin.get<HomeViewModel>()
            val second = app.koin.get<HomeViewModel>()
            assertNotSame(first, second) // Each owner gets a factory VM; Activity delegate retains it.
            assertEquals(graph.getAppInfo.execute(), first.state.value.info)
            assertNull(GlobalContext.getOrNull())
        } finally { app.close() }
    }

    @Test fun fakeCaseOverridesLocallyWithoutChangingOtherContainers() {
        val fake = AppInfo("Fake", "No network")
        val overrides = module {
            factory { GetAppInfo(object : AppInfoRepository { override fun getInfo() = fake }) }
        }
        val app = koinApplication { modules(androidModule(), overrides) }
        val independent = koinApplication { modules(androidModule()) }
        try {
            assertEquals(fake, app.koin.get<HomeViewModel>().state.value.info)
            assertEquals("ClimateData", independent.koin.get<HomeViewModel>().state.value.info?.name)
            assertNotSame(app.koin.get<AppGraph>(), independent.koin.get<AppGraph>())
        } finally { app.close(); independent.close() }
        assertNull(GlobalContext.getOrNull())
    }

    @Test fun missingCaseFailsInsteadOfConstructingAHiddenFallback() {
        val app = koinApplication { modules(module { viewModel { HomeViewModel(get()) } }) }
        try {
            val error = assertFailsWith<InstanceCreationException> { app.koin.get<HomeViewModel>() }
            assertTrue(generateSequence<Throwable>(error) { it.cause }.any { it is NoDefinitionFoundException })
        } finally { app.close() }
    }

    private class Resource { var closed = false }
    @Test fun closingContainerClosesItsOwnedResourcesNotAnotherGraphs() {
        fun resources() = module { single { Resource() } onClose { it?.closed = true } }
        val first = koinApplication { modules(resources()) }
        val second = koinApplication { modules(resources()) }
        val a = first.koin.get<Resource>()
        val b = second.koin.get<Resource>()
        try {
            first.close()
            assertTrue(a.closed)
            assertFalse(b.closed)
        } finally { second.close() }
        assertTrue(b.closed)
    }
}
