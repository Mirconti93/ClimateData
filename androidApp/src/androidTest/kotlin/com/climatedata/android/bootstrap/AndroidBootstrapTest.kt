package com.climatedata.android.bootstrap

import android.app.Instrumentation
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import com.climatedata.android.di.androidModule
import com.climatedata.bootstrap.AndroidAppGraph
import com.climatedata.bootstrap.AppGraph
import com.climatedata.domain.model.LocationSearchResult
import com.climatedata.domain.usecase.SearchLocations
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.*
import org.koin.dsl.koinApplication

class AndroidBootstrapTest(private val instrumentation: Instrumentation) {
    private class Consumer(private val search: SearchLocations) : ViewModel() {
        fun start(name: String) = viewModelScope.async { search.execute(name) }
    }

    fun realOkHttpFactory() {
        val graph = AndroidAppGraph.create()
        try {
            check(!graph.isClosed)
            check(graph.getAppInfo.execute().name == "ClimateData")
            check(graph.searchLocations === graph.searchLocations)
            check(graph.getWeatherComparison === graph.getWeatherComparison)
        } finally { graph.close(); graph.close() }
        check(graph.isClosed)
    }

    fun isolatedGraphs() = runBlocking {
        withTimeout(15_000) {
            val first = AppGraph.create(MockEngine { respond("{}", HttpStatusCode.OK) })
            val second = AppGraph.create(MockEngine { respond("{}", HttpStatusCode.OK) })
            try {
                first.close()
                check(!second.isClosed)
                check(second.searchLocations.execute("Legnano") == LocationSearchResult.Success(emptyList()))
            } finally { first.close(); second.close() }
        }
    }

    fun viewModelCancellation() = runBlocking {
        withTimeout(15_000) {
            val started = CompletableDeferred<Unit>()
            val graph = AppGraph.create(MockEngine { request ->
                if (request.url.parameters["name"] == "cancel") { started.complete(Unit); awaitCancellation() }
                else respond("{}", HttpStatusCode.OK)
            })
            val app = koinApplication { modules(androidModule { graph }) }
            val stores = listOf(ViewModelStore(), ViewModelStore())
            lateinit var cancelled: Deferred<LocationSearchResult>
            lateinit var survivor: Deferred<LocationSearchResult>
            try {
                instrumentation.runOnMainSync {
                    val first = Consumer(app.koin.get())
                    val second = Consumer(app.koin.get())
                    stores[0].put("first", first); stores[1].put("second", second)
                    cancelled = first.start("cancel")
                    survivor = second.start("survivor")
                }
                started.await()
                instrumentation.runOnMainSync { stores[0].clear() }
                try { cancelled.await(); error("Cleared ViewModel request survived") } catch (_: CancellationException) { }
                check(survivor.await() == LocationSearchResult.Success(emptyList()))
                check(!graph.isClosed)
                check(graph.searchLocations.execute("later") == LocationSearchResult.Success(emptyList()))
            } finally {
                instrumentation.runOnMainSync { stores.forEach { it.clear() } }
                app.close()
            }
            check(graph.isClosed)
        }
    }
}
