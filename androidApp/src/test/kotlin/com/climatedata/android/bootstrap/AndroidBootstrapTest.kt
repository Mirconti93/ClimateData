package com.climatedata.android.bootstrap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import com.climatedata.android.di.androidModule
import com.climatedata.bootstrap.AppGraph
import com.climatedata.domain.model.LocationSearchResult
import com.climatedata.domain.usecase.SearchLocations
import com.climatedata.domain.usecase.GetWeatherComparison
import io.ktor.client.engine.mock.*
import io.ktor.http.HttpStatusCode
import kotlin.test.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import org.koin.dsl.koinApplication

@OptIn(ExperimentalCoroutinesApi::class)
class AndroidBootstrapTest {
    private class Consumer(private val search: SearchLocations) : ViewModel() {
        fun start(name: String) = viewModelScope.async { search.execute(name) }
    }

    @Test fun koinResolvesSharedCasesAndClosesGraphExactlyAtContainerBoundary() = runTest {
        val engine = MockEngine(MockEngineConfig().apply { dispatcher = StandardTestDispatcher(testScheduler); addHandler { respond("{}", HttpStatusCode.OK) } })
        val graph = AppGraph.create(engine, monotonicMillis = { testScheduler.currentTime })
        val app = koinApplication { modules(androidModule { graph }) }
        try {
            assertSame(graph, app.koin.get<AppGraph>())
            assertSame(graph.searchLocations, app.koin.get<SearchLocations>())
            assertSame(graph.getWeatherComparison, app.koin.get<GetWeatherComparison>())
            assertEquals(LocationSearchResult.Success(emptyList()), app.koin.get<SearchLocations>().execute("Legnano"))
        } finally { app.close() }
        assertTrue(graph.isClosed)
        graph.close()
    }

    @Test fun clearingViewModelCancelsOnlyItsConsumerAndPreservesApplicationClient() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val firstStore = ViewModelStore()
        val secondStore = ViewModelStore()
        val engine = MockEngine(MockEngineConfig().apply {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request -> if (request.url.parameters["name"] == "cancel") awaitCancellation() else respond("{}", HttpStatusCode.OK) }
        })
        val graph = AppGraph.create(engine, monotonicMillis = { testScheduler.currentTime })
        try {
            val first = Consumer(graph.searchLocations)
            val second = Consumer(graph.searchLocations)
            firstStore.put("first", first); secondStore.put("second", second)
            val cancelled = first.start("cancel")
            runCurrent()
            val survivor = second.start("survivor")
            firstStore.clear()
            assertFailsWith<CancellationException> { cancelled.await() }
            assertEquals(LocationSearchResult.Success(emptyList()), survivor.await())
            assertFalse(graph.isClosed)
            assertEquals(LocationSearchResult.Success(emptyList()), second.start("later").await())
        } finally { firstStore.clear(); secondStore.clear(); graph.close(); Dispatchers.resetMain() }
    }
}
