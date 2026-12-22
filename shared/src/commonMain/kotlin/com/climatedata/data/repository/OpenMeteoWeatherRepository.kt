package com.climatedata.data.repository

import com.climatedata.data.mapper.toWeather
import com.climatedata.data.remote.decodeArchive
import com.climatedata.data.remote.RequestScheduler
import com.climatedata.data.remote.RequestTimedOut
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.WeatherRepository
import com.climatedata.domain.repository.WeatherWindow
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlin.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.datetime.*
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.*

/** Planned ERA5 windows only; one scheduler is shared with geocoding by the composition root. */
internal class OpenMeteoWeatherRepository(private val client: HttpClient, private val clock: Clock,
    private val scheduler: RequestScheduler) : WeatherRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val coverageStart = LocalDate(1940, 1, 1)
    private fun previous(date: LocalDate) = LocalDate.fromEpochDays(date.toEpochDays() - 1)
    private fun next(date: LocalDate) = LocalDate.fromEpochDays(date.toEpochDays() + 1)

    override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult {
        try {
            require(window.startDate <= window.endDate)
            require(window.startDate.year in 1..9999 && window.endDate.year in 1..9999)
            GeoCoordinates(location.latitude, location.longitude)
            TimeZone.of(requireNotNull(location.timeZoneId).also { require(it.isNotBlank()) })
        } catch (_: IllegalArgumentException) { return failure(RetrievalError.INVALID_PROVIDER_REQUEST) }
        if (window.endDate < coverageStart) return WeatherLoadResult.Unavailable(listOf(UnavailableWeatherWindow(window, CellStatus.OUT_OF_COVERAGE)))
        val unavailable = mutableListOf<UnavailableWeatherWindow>()
        val clipped = WeatherWindow(maxOf(window.startDate, coverageStart), window.endDate)
        if (window.startDate < coverageStart) unavailable += UnavailableWeatherWindow(WeatherWindow(window.startDate, previous(coverageStart)), CellStatus.OUT_OF_COVERAGE)
        if (clipped.endDate.toEpochDays() - clipped.startDate.toEpochDays() >= 366) return failure(RetrievalError.INVALID_PROVIDER_REQUEST)
        var result = loadWindow(location, clipped)
        val through = (result as? WeatherLoadResult.Failure)?.availableThrough
        if (through != null) {
            val tail = WeatherWindow(maxOf(clipped.startDate, next(through)), clipped.endDate)
            unavailable += UnavailableWeatherWindow(tail, CellStatus.PENDING_PUBLICATION)
            if (through < clipped.startDate) return WeatherLoadResult.Unavailable(unavailable.toList())
            // Exactly one bounded recovery, only for an explicitly interpretable provider range.
            result = loadWindow(location, WeatherWindow(clipped.startDate, through))
        }
        if (result is WeatherLoadResult.Success) {
            val today = clock.now().toLocalDateTime(TimeZone.of(requireNotNull(location.timeZoneId))).date
            val recent = maxOf(clipped.startDate.toEpochDays(), today.toEpochDays() - 5)
            val byDate = result.days.associateBy { it.date }
            for (day in recent..minOf(clipped.endDate.toEpochDays(), today.toEpochDays())) {
                val date = LocalDate.fromEpochDays(day)
                val value = byDate[date]
                if (unavailable.none { date >= it.window.startDate && date <= it.window.endDate } &&
                    (value == null || (value.minimumCelsius == null && value.meanCelsius == null && value.maximumCelsius == null && value.weatherCode == null))) {
                    unavailable += UnavailableWeatherWindow(WeatherWindow(date, date), CellStatus.PENDING_PUBLICATION)
                }
            }
        }
        return when (result) {
            is WeatherLoadResult.Success -> result.copy(unavailable = unavailable.toList())
            is WeatherLoadResult.Failure -> result.copy(unavailable = unavailable.toList())
            is WeatherLoadResult.Unavailable -> result
        }
    }

    private suspend fun loadWindow(location: Location, window: WeatherWindow): WeatherLoadResult = try {
        scheduler.execute {
            val response = client.get("https://archive-api.open-meteo.com/v1/archive") {
                expectSuccess = false
                parameter("latitude", location.latitude)
                parameter("longitude", location.longitude)
                parameter("start_date", window.startDate.toString())
                parameter("end_date", window.endDate.toString())
                parameter("daily", "temperature_2m_min,temperature_2m_mean,temperature_2m_max,weather_code")
                parameter("timezone", location.timeZoneId)
                parameter("temperature_unit", "celsius")
                parameter("models", "era5")
            }
            when (response.status.value) {
                200 -> decodeArchive(json, response.bodyAsText()).toWeather(location, window, clock.now())
                429 -> {
                    scheduler.rateLimited(response.headers["Retry-After"])
                    failure(RetrievalError.RATE_LIMITED)
                }
                400 -> WeatherLoadResult.Failure(RetrievalError.INVALID_PROVIDER_REQUEST, availableThrough(response.bodyAsText(), window))
                in 401..499 -> failure(RetrievalError.INVALID_PROVIDER_REQUEST)
                else -> failure(RetrievalError.SERVICE)
            }
        }
    } catch (_: RequestTimedOut) { failure(RetrievalError.TIMEOUT)
    } catch (cancelled: CancellationException) { throw cancelled
    } catch (_: HttpRequestTimeoutException) {
        currentCoroutineContext().ensureActive(); failure(RetrievalError.TIMEOUT)
    } catch (_: IOException) {
        currentCoroutineContext().ensureActive(); failure(RetrievalError.NETWORK)
    } catch (_: SerializationException) { failure(RetrievalError.MALFORMED_RESPONSE)
    } catch (_: IllegalArgumentException) { failure(RetrievalError.MALFORMED_RESPONSE) }

    private fun availableThrough(body: String, window: WeatherWindow): LocalDate? = try {
        val root = json.parseToJsonElement(body).jsonObject
        val reason = root["reason"]?.jsonPrimitive?.takeIf { it.isString }?.content
        val range = Regex("Parameter '(?:start_date|end_date)' is out of allowed range from ([0-9]{4}-[0-9]{2}-[0-9]{2}) to ([0-9]{4}-[0-9]{2}-[0-9]{2})").matchEntire(reason?.trim()?.removeSuffix(".") ?: "")
        if (root["error"]?.jsonPrimitive?.booleanOrNull != true || range == null) null
        else {
            val from = LocalDate.parse(range.groupValues[1])
            val through = LocalDate.parse(range.groupValues[2])
            through.takeIf { from <= window.startDate && it >= coverageStart && it >= from && it < window.endDate }
        }
    } catch (_: IllegalArgumentException) { null }

    private fun failure(error: RetrievalError) = WeatherLoadResult.Failure(error)
}
