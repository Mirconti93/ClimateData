package com.climatedata

import com.climatedata.data.repository.OpenMeteoWeatherRepository
import com.climatedata.data.remote.RequestScheduler
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.WeatherWindow
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.*
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.datetime.*
import kotlinx.io.IOException
import kotlinx.serialization.json.*

class ArchiveContractTest {
    private val location = Location(3174921, "Legnano", 45.59788, 8.91506, "Europe/Rome")
    private val window = WeatherWindow(LocalDate(2025, 8, 1), LocalDate(2025, 8, 2))
    private val instant = Instant.parse("2025-08-01T05:00:00Z")
    private val clock = object : Clock { override fun now() = instant }
    private val fixture = """{
        "latitude":45.5,"longitude":9.0,"timezone":"Europe/Rome","utc_offset_seconds":7200,
        "daily_units":{"time":"iso8601","temperature_2m_min":"°C","temperature_2m_mean":"°C","temperature_2m_max":"°C","weather_code":"wmo code"},
        "daily":{"time":["2025-08-01","2025-08-02"],"temperature_2m_min":[0,-5],"temperature_2m_mean":[12.3,null],"temperature_2m_max":[20,0],"weather_code":[0,999]}
    }"""

    private fun change(section: String?, key: String, value: JsonElement?, source: String = fixture): String {
        val root = Json.parseToJsonElement(source).jsonObject.toMutableMap()
        val target = if (section == null) root else root.getValue(section).jsonObject.toMutableMap()
        if (value == null) target.remove(key) else target[key] = value
        if (section != null) root[section] = JsonObject(target)
        return JsonObject(root).toString()
    }

    private suspend fun withEngine(engine: MockEngine, block: suspend (OpenMeteoWeatherRepository) -> Unit) {
        val confined = MockEngine(MockEngineConfig().apply {
            dispatcher = StandardTestDispatcher(requireNotNull(currentCoroutineContext()[TestCoroutineScheduler]))
            engine.config.requestHandlers.forEach { addHandler(it) }
        })
        val client = HttpClient(confined) { expectSuccess = true }
        var ticks = 0L
        try { block(OpenMeteoWeatherRepository(client, clock, RequestScheduler(nowMillis = { ticks }, wait = { ticks += it }, clock = clock))) }
        finally { client.close(); confined.close(); engine.close() }
    }

    private suspend fun load(body: String = fixture, selected: Location = location, status: Int = 200): WeatherLoadResult {
        var result: WeatherLoadResult? = null
        withEngine(MockEngine { respond(body, HttpStatusCode.fromValue(status), headersOf(HttpHeaders.ContentType, "application/json")) }) {
            result = it.load(selected, window)
        }
        return requireNotNull(result)
    }

    private suspend fun malformed(body: String) {
        assertEquals(WeatherLoadResult.Failure(RetrievalError.MALFORMED_RESPONSE), load(body), body)
    }

    @Test fun exactEra5RequestUsesSelectedCoordinatesFullDatesAndDailyVariables() = runTest {
        var calls = 0
        withEngine(MockEngine { request ->
            calls++
            assertEquals(HttpMethod.Get, request.method)
            assertEquals(URLProtocol.HTTPS, request.url.protocol)
            assertEquals("archive-api.open-meteo.com", request.url.host)
            assertEquals("/v1/archive", request.url.encodedPath)
            val expected = mapOf("latitude" to "45.59788", "longitude" to "8.91506", "start_date" to "2025-08-01", "end_date" to "2025-08-02", "daily" to "temperature_2m_min,temperature_2m_mean,temperature_2m_max,weather_code", "timezone" to "Europe/Rome", "temperature_unit" to "celsius", "models" to "era5")
            assertEquals(expected.keys, request.url.parameters.names())
            for ((key, value) in expected) assertEquals(listOf(value), request.url.parameters.getAll(key))
            respond(fixture, HttpStatusCode.OK)
        }) { assertIs<WeatherLoadResult.Success>(it.load(location, window)) }
        assertEquals(1, calls)
    }

    @Test fun zeroNullUnknownAndProviderMeanRemainDistinct() = runTest {
        val days = assertIs<WeatherLoadResult.Success>(load()).days
        assertEquals(2, days.size)
        assertEquals(LocalDate(2025, 8, 1), days[0].date)
        assertEquals(0.0, days[0].minimumCelsius)
        assertEquals(CellStatus.AVAILABLE, days[0].minimum.status)
        assertEquals(12.3, days[0].meanCelsius)
        assertNotEquals(10.0, days[0].meanCelsius)
        assertEquals(WeatherCondition.CLEAR_SKY, days[0].condition)
        assertNull(days[1].meanCelsius)
        assertEquals(CellStatus.MISSING, days[1].mean.status)
        assertEquals(-5.0, days[1].minimumCelsius)
        assertEquals(0.0, days[1].maximumCelsius)
        assertEquals(999, days[1].weatherCode)
        assertEquals(WeatherCondition.UNKNOWN, days[1].condition)
    }

    @Test fun provenancePreservesRequestedAndGridCoordinatesAndInjectedClock() = runTest {
        val provenance = assertIs<WeatherLoadResult.Success>(load()).provenance
        assertEquals(WeatherSource.OPEN_METEO, provenance.source)
        assertEquals(WeatherDataset.ERA5, provenance.dataset)
        assertEquals(DatasetNature.REANALYSIS, provenance.nature)
        assertEquals(GeoCoordinates(45.59788, 8.91506), provenance.requestedCoordinates)
        assertEquals(GeoCoordinates(45.5, 9.0), provenance.gridCoordinates)
        assertNotEquals(provenance.gridCoordinates, provenance.requestedCoordinates)
        assertEquals("Europe/Rome", provenance.timeZoneId)
        assertEquals(instant, provenance.retrievedAt)
    }

    @Test fun absentOrNullOptionalArraysProduceMissingNotSyntheticMeasurements() = runTest {
        for (field in listOf("temperature_2m_min", "temperature_2m_mean", "temperature_2m_max", "weather_code")) {
            for (value in listOf(null, JsonNull)) {
                val body = change("daily_units", field, null, change("daily", field, value))
                val day = assertIs<WeatherLoadResult.Success>(load(body)).days.first()
                when (field) {
                    "temperature_2m_min" -> assertNull(day.minimumCelsius)
                    "temperature_2m_mean" -> assertNull(day.meanCelsius)
                    "temperature_2m_max" -> assertNull(day.maximumCelsius)
                    else -> { assertNull(day.weatherCode); assertNull(day.condition) }
                }
            }
        }
    }

    @Test fun unknownFieldsAreIgnoredButRequiredMetadataIsNotInvented() = runTest {
        assertIs<WeatherLoadResult.Success>(load(change(null, "new_field", JsonPrimitive("ignored"))))
        val extension = assertIs<WeatherLoadResult.Success>(load(change("daily", "extra", Json.parseToJsonElement("[4,5]"))))
        assertEquals(DailyMetricValue.Number(4.0), extension.days.first().metrics["extra"]?.value)
        malformed(change("daily", "extra", JsonArray(emptyList())))
        for (key in listOf("latitude", "longitude", "timezone", "daily_units", "daily")) malformed(change(null, key, null))
        malformed(change("daily", "time", null))
    }

    @Test fun inconsistentArrayLengthsRejectTheEntireWindow() = runTest {
        for (key in listOf("temperature_2m_min", "temperature_2m_mean", "temperature_2m_max", "weather_code")) {
            for (array in listOf("[]", "[0]", "[0,0,0]")) malformed(change("daily", key, Json.parseToJsonElement(array)))
        }
    }

    @Test fun duplicateInvalidAndOutOfWindowDatesAreRejected() = runTest {
        for (dates in listOf("[\"2025-08-01\",\"2025-08-01\"]", "[\"2025-07-31\",\"2025-08-02\"]", "[\"2025-08-01\",\"2025-08-03\"]", "[\"2025-02-30\",\"2025-08-02\"]", "[\"2025-8-01\",\"2025-08-02\"]", "[\"2025-08-01T00:00\",\"2025-08-02\"]")) malformed(change("daily", "time", Json.parseToJsonElement(dates)))
    }

    @Test fun wrongOrMissingUnitsFailInsteadOfConvertingOrGuessing() = runTest {
        for ((key, wrong) in listOf("time" to "unixtime", "temperature_2m_min" to "°F", "temperature_2m_mean" to "kelvin", "temperature_2m_max" to "fahrenheit", "weather_code" to "unknown")) {
            malformed(change("daily_units", key, JsonPrimitive(wrong)))
            malformed(change("daily_units", key, null))
        }
    }

    @Test fun wrongTimeZoneIsRejectedEvenWithSameUtcOffset() = runTest {
        malformed(change(null, "timezone", JsonPrimitive("Europe/Paris")))
        malformed(change(null, "timezone", JsonPrimitive("UTC")))
        malformed(change(null, "timezone", JsonNull))
    }

    @Test fun selectedLocalDatesAreIndependentOfDeviceTimeZone() = runTest {
        val deviceDate = instant.toLocalDateTime(TimeZone.currentSystemDefault()).date
        val zone = listOf("Pacific/Honolulu", "Asia/Tokyo").first { instant.toLocalDateTime(TimeZone.of(it)).date != deviceDate }
        val result = assertIs<WeatherLoadResult.Success>(load(change(null, "timezone", JsonPrimitive(zone)), location.copy(timeZoneId = zone)))
        assertEquals(listOf(window.startDate, window.endDate), result.days.map { it.date })
        assertEquals(zone, result.provenance.timeZoneId)
    }

    @Test fun nonFiniteTemperaturesInvalidGridAndFractionalCodesAreRejected() = runTest {
        for (field in listOf("temperature_2m_min", "temperature_2m_mean", "temperature_2m_max")) {
            for (invalid in listOf("NaN", "Infinity", "-Infinity", "1e999")) malformed(fixture.replace(Regex("\"$field\":\\[[^]]*]"), "\"$field\":[$invalid,0]"))
        }
        for (field in listOf("temperature_2m_min", "temperature_2m_mean", "temperature_2m_max", "weather_code")) {
            malformed(change("daily", field, JsonArray(listOf(JsonPrimitive("0"), JsonPrimitive(0)))))
            malformed(change("daily", field, JsonArray(listOf(JsonPrimitive(true), JsonPrimitive(0)))))
        }
        malformed(change(null, "latitude", JsonPrimitive("45.5")))
        malformed(change(null, "longitude", JsonPrimitive(false)))
        malformed(change(null, "latitude", JsonPrimitive(91)))
        malformed(change(null, "longitude", JsonPrimitive(181)))
        malformed(change("daily", "weather_code", Json.parseToJsonElement("[0,1.5]")))
        malformed(change("daily", "weather_code", Json.parseToJsonElement("[0,2147483648]")))
    }

    @Test fun emptyAndPartialDateListsDoNotInventAdditionalDays() = runTest {
        var empty = fixture
        for (field in listOf("time", "temperature_2m_min", "temperature_2m_mean", "temperature_2m_max", "weather_code")) empty = change("daily", field, JsonArray(emptyList()), empty)
        assertTrue(assertIs<WeatherLoadResult.Success>(load(empty)).days.isEmpty())
        var partial = change("daily", "time", Json.parseToJsonElement("[\"2025-08-01\"]"))
        for (field in listOf("temperature_2m_min", "temperature_2m_mean", "temperature_2m_max", "weather_code")) partial = change("daily", field, Json.parseToJsonElement("[0]"), partial)
        assertEquals(listOf(window.startDate), assertIs<WeatherLoadResult.Success>(load(partial)).days.map { it.date })
    }

    @Test fun malformedJsonAndProviderErrorAreNotEmptySuccesses() = runTest {
        for (body in listOf("not json", "[]", "null", "{}", change(null, "error", JsonPrimitive(true)))) malformed(body)
    }

    @Test fun invalidInputPreventsHttpRatherThanFallingBackToDeviceDefaults() = runTest {
        var calls = 0
        withEngine(MockEngine { calls++; error("Invalid input reached HTTP") }) { repository ->
            for (zone in listOf(null, "", "Not/AZone")) assertEquals(WeatherLoadResult.Failure(RetrievalError.INVALID_PROVIDER_REQUEST), repository.load(location.copy(timeZoneId = zone), window))
            assertEquals(WeatherLoadResult.Failure(RetrievalError.INVALID_PROVIDER_REQUEST), repository.load(location, WeatherWindow(window.endDate, window.startDate)))
            assertEquals(WeatherLoadResult.Failure(RetrievalError.INVALID_PROVIDER_REQUEST), repository.load(location.copy(latitude = Double.NaN), window))
        }
        assertEquals(0, calls)
    }

    @Test fun networkTimeoutHttpErrorsAndCancellationRemainTyped() = runTest {
        withEngine(MockEngine { throw IOException("offline") }) { assertEquals(WeatherLoadResult.Failure(RetrievalError.NETWORK), it.load(location, window)) }
        withEngine(MockEngine { request -> throw HttpRequestTimeoutException(request) }) { assertEquals(WeatherLoadResult.Failure(RetrievalError.TIMEOUT), it.load(location, window)) }
        withEngine(MockEngine { throw CancellationException("cancel archive") }) { assertFailsWith<CancellationException> { it.load(location, window) } }
        for ((code, error) in listOf(400 to RetrievalError.INVALID_PROVIDER_REQUEST, 429 to RetrievalError.RATE_LIMITED, 500 to RetrievalError.SERVICE)) assertEquals(WeatherLoadResult.Failure(error), load("error body", status = code))
    }
}
