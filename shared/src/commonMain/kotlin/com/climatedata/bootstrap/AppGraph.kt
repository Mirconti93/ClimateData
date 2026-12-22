package com.climatedata.bootstrap

import com.climatedata.data.remote.RequestScheduler
import com.climatedata.data.repository.LocalAppInfoRepository
import com.climatedata.data.repository.OpenMeteoLocationRepository
import com.climatedata.data.repository.OpenMeteoWeatherRepository
import com.climatedata.domain.model.Location
import com.climatedata.domain.model.LocationSearchResult
import com.climatedata.domain.model.WeatherLoadResult
import com.climatedata.domain.repository.LocationRepository
import com.climatedata.domain.repository.WeatherRepository
import com.climatedata.domain.repository.WeatherWindow
import com.climatedata.domain.usecase.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Clock
import kotlinx.coroutines.*

/** Manual composition root. create transfers engine ownership; the no-arg graph stays local-only. */
@OptIn(ExperimentalAtomicApi::class)
class AppGraph private constructor(private val engine: HttpClientEngine?, clock: Clock, monotonicMillis: (() -> Long)?) {
    constructor() : this(null, Clock.System, null)
    private val closed = AtomicBoolean(false)
    private val lifetime = SupervisorJob()
    private val scope = CoroutineScope(lifetime + Dispatchers.Default)
    private val client = engine?.let { HttpClient(it) { followRedirects = false } }
    private val scheduler = RequestScheduler(nowMillis = monotonicMillis, clock = clock)
    val isClosed: Boolean get() = closed.load()
    val getAppInfo = GetAppInfo(LocalAppInfoRepository())
    val validateComparisonQuery = ValidateComparisonQuery(clock)
    private val search = client?.let {
        val repository = OpenMeteoLocationRepository(it, scheduler)
        SearchLocations(object : LocationRepository {
            override suspend fun search(name: String): LocationSearchResult = owned { repository.search(name) }
        })
    }
    private val comparison = client?.let {
        val repository = OpenMeteoWeatherRepository(it, clock, scheduler)
        GetWeatherComparison(object : WeatherRepository {
            override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult = owned { repository.load(location, window) }
        })
    }
    val searchLocations: SearchLocations get() = checkNotNull(search) { "Network graph must be created with an engine" }
    val getWeatherComparison: GetWeatherComparison get() = checkNotNull(comparison) { "Network graph must be created with an engine" }

    private suspend fun <T> owned(block: suspend () -> T): T {
        if (isClosed) throw CancellationException("Application graph is closed")
        val request = scope.async(currentCoroutineContext().minusKey(Job)) { block() }
        return try { request.await() } finally { request.cancel() }
    }

    /** Does not belong to a ViewModel. Cancel graph-owned requests, then close both resources once. */
    fun close() {
        if (closed.compareAndSet(false, true)) {
            lifetime.cancel()
            try { client?.close() } finally { engine?.close() }
        }
    }

    companion object {
        fun create(engine: HttpClientEngine, clock: Clock = Clock.System, monotonicMillis: (() -> Long)? = null): AppGraph = AppGraph(engine, clock, monotonicMillis)
    }
}
