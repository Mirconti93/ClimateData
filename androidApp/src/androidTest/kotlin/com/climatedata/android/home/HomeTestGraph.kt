package com.climatedata.android.home

import android.app.Application
import com.climatedata.android.di.androidModule
import com.climatedata.bootstrap.AppGraph
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Clock
import kotlin.time.Instant

/** Owns the process's test container before any Activity exists: never overrides live bindings. */
object HomeTestGraph {
    val calls = AtomicInteger()
    var now: Instant = Instant.parse("2030-01-01T00:00:00Z")
    lateinit var graph: AppGraph
    var weatherAnswer: (suspend MockRequestHandleScope.(io.ktor.client.request.HttpRequestData) -> io.ktor.client.request.HttpResponseData)? = null
    fun start(application: Application) {
        val ticks = java.util.concurrent.atomic.AtomicLong()
        graph = AppGraph.create(MockEngine { request ->
            calls.incrementAndGet()
            if (request.url.host.startsWith("geocoding")) respond("""{"results":[{"id":1,"name":"Legnano","latitude":45.6,"longitude":8.9,"timezone":"Europe/Rome","admin1":"Lombardia"}]}""", HttpStatusCode.OK)
            else if (weatherAnswer != null) requireNotNull(weatherAnswer).invoke(this, request)
            else {
                val date = requireNotNull(request.url.parameters["start_date"])
                respond("""{"latitude":45.5,"longitude":9,"timezone":"Europe/Rome","daily_units":{"time":"iso8601","temperature_2m_min":"°C","temperature_2m_mean":"°C","temperature_2m_max":"°C","weather_code":"wmo code"},"daily":{"time":["$date"],"temperature_2m_min":[1],"temperature_2m_mean":[2],"temperature_2m_max":[3],"weather_code":[0]}}""", HttpStatusCode.OK)
            }
        }, object : Clock { override fun now() = HomeTestGraph.now }, monotonicMillis = { ticks.addAndGet(1000) })
        startKoin { androidContext(application); modules(androidModule { graph }) }
    }
    fun close() { stopKoin(); graph.close() }
}
