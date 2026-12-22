package com.climatedata

import com.climatedata.bootstrap.AppGraph
import com.climatedata.domain.model.*
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.mock.*
import io.ktor.http.HttpStatusCode
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*

@OptIn(ExperimentalCoroutinesApi::class)
class BootstrapTest {
    private class TrackedEngine(private val delegate: HttpClientEngine) : HttpClientEngine by delegate {
        var closes = 0
        override fun close() { closes++; delegate.close() }
    }
    private fun TestScope.engine(handler: MockRequestHandler) = TrackedEngine(MockEngine(MockEngineConfig().apply {
        dispatcher = StandardTestDispatcher(testScheduler); addHandler(handler)
    }))
    private fun TestScope.graph(engine: HttpClientEngine) = AppGraph.create(engine,
        object : Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }, { testScheduler.currentTime })

    @Test fun resolvesPublicUseCasesAndKeepsLocalSentinel() = runTest {
        var calls = 0
        val engine = engine { calls++; respond("{}", HttpStatusCode.OK) }
        val graph = graph(engine)
        try {
            assertEquals("ClimateData", graph.getAppInfo.execute().name)
            assertSame(graph.searchLocations, graph.searchLocations)
            assertSame(graph.getWeatherComparison, graph.getWeatherComparison)
            assertSame(graph.validateComparisonQuery, graph.validateComparisonQuery)
            assertEquals(LocationSearchResult.Success(emptyList()), graph.searchLocations.execute("Legnano"))
            assertEquals(1, calls)
        } finally { graph.close() }
        assertEquals(1, engine.closes)
    }

    @Test fun closeIsIdempotentAndRejectsFutureNetworkCalls() = runTest {
        val engine = engine { error("Closed graph reached HTTP") }
        val graph = graph(engine)
        graph.close(); graph.close()
        assertTrue(graph.isClosed)
        assertEquals(1, engine.closes)
        assertFailsWith<CancellationException> { graph.searchLocations.execute("Legnano") }
    }

    @Test fun closingOneGraphDoesNotAffectIndependentGraph() = runTest {
        val firstEngine = engine { respond("{}", HttpStatusCode.OK) }
        val secondEngine = engine { respond("{}", HttpStatusCode.OK) }
        val first = graph(firstEngine)
        val second = graph(secondEngine)
        try {
            first.close()
            assertFalse(second.isClosed)
            assertEquals(LocationSearchResult.Success(emptyList()), second.searchLocations.execute("Roma"))
            assertEquals(1, firstEngine.closes)
            assertEquals(0, secondEngine.closes)
        } finally { first.close(); second.close() }
        assertEquals(1, secondEngine.closes)
    }

    @Test fun closingGraphCancelsItsRequestsWithoutReportingNetworkFailure() = runTest {
        val started = CompletableDeferred<Unit>()
        val engine = engine { started.complete(Unit); awaitCancellation() }
        val graph = graph(engine)
        val request = async { graph.searchLocations.execute("Legnano") }
        started.await(); graph.close()
        assertFailsWith<CancellationException> { request.await() }
        assertEquals(1, engine.closes)
    }

    @Test fun cancellingOneConsumerDoesNotCloseClientOrInterruptAnother() = runTest {
        val engine = engine { request ->
            if (request.url.parameters["name"] == "cancel") awaitCancellation()
            else { delay(10); respond("{}", HttpStatusCode.OK) }
        }
        val graph = graph(engine)
        try {
            val first = async { graph.searchLocations.execute("cancel") }
            runCurrent()
            val second = async { graph.searchLocations.execute("survivor") }
            first.cancelAndJoin()
            assertEquals(LocationSearchResult.Success(emptyList()), second.await())
            assertFalse(graph.isClosed)
            assertEquals(0, engine.closes)
            assertEquals(LocationSearchResult.Success(emptyList()), graph.searchLocations.execute("later"))
        } finally { graph.close() }
    }

    @Test fun localOnlyGraphHasNoHiddenTransportFallback() = runTest {
        val graph = AppGraph()
        try {
            assertEquals("ClimateData", graph.getAppInfo.execute().name)
            assertFailsWith<IllegalStateException> { graph.searchLocations }
            assertFailsWith<IllegalStateException> { graph.getWeatherComparison }
        } finally { graph.close() }
    }
}
