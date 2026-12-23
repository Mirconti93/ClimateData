package com.climatedata

import com.climatedata.data.remote.RequestScheduler
import com.climatedata.data.repository.OpenMeteoWeatherRepository
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.WeatherWindow
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlin.test.*
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.test.*
import kotlinx.datetime.LocalDate

class DailyMetricArchiveTest {
    private val location = Location(1, "Legnano", 45.6, 8.9, "Europe/Rome")
    private val window = WeatherWindow(LocalDate(2025, 8, 1), LocalDate(2025, 8, 2))
    private fun body(values: String, units: String = "", dates: String = "\"2025-08-01\",\"2025-08-02\"") = """{
        "latitude":45.5,"longitude":9,"timezone":"Europe/Rome","elevation":100,
        "daily_units":{"time":"iso8601"$units},
        "daily":{"time":[$dates]$values}}
    """
    private suspend fun TestScope.load(body: String): WeatherLoadResult {
        val engine = MockEngine(MockEngineConfig().apply {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
                assertEquals("temperature_2m_min,temperature_2m_mean,temperature_2m_max,weather_code", request.url.parameters["daily"])
                assertEquals("era5", request.url.parameters["models"])
                respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            }
        })
        val client = HttpClient(engine) { expectSuccess = true }
        val clock = object : Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }
        var ticks = 0L
        return try {
            OpenMeteoWeatherRepository(client, clock, RequestScheduler(nowMillis = { ticks }, wait = { ticks += it }, clock = clock)).load(location, window)
        } finally { client.close(); engine.close() }
    }

    @Test fun parsedAdditionalValuesReachSnapshotDayThroughRealRepository() = runTest {
        val engine = MockEngine(MockEngineConfig().apply {
            dispatcher = StandardTestDispatcher(testScheduler)
            addHandler { request ->
                val start = requireNotNull(request.url.parameters["start_date"])
                val end = requireNotNull(request.url.parameters["end_date"])
                respond(body(",\"extra_number\":[4,5]", ",\"extra_number\":\"mm\"", "\"$start\",\"$end\""), HttpStatusCode.OK)
            }
        })
        val client = HttpClient(engine) { expectSuccess = true }
        val clock = object : Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }
        var ticks = 0L
        try {
            val repository = OpenMeteoWeatherRepository(client, clock, RequestScheduler(nowMillis = { ticks }, wait = { ticks += it }, clock = clock))
            val result = com.climatedata.domain.usecase.GetWeatherComparison(repository).execute(
                ComparisonQuery(location, window.startDate, window.endDate, 1))
            for (offset in 0..1) for (day in 1..2) {
                val metric = result.day(offset, CalendarPosition(0, 8, day)).weather?.metrics?.get("extra_number")
                assertEquals(DailyMetricValue.Number((day + 3).toDouble()), metric?.value)
                assertEquals("mm", metric?.descriptor?.unit)
            }
            assertEquals(0, result.failedWindows)
            assertTrue(result.metricDescriptors.any { it.id == "extra_number" })
        } finally { client.close(); engine.close() }
    }

    @Test fun preservesAdditionalNumbersUnitsAndMetadataExclusion() = runTest {
        val result = assertIs<WeatherLoadResult.Success>(load(body(",\"extra_number\":[0,3.5],\"technical_scalar\":123", ",\"extra_number\":\"mm\"")))
        assertEquals(DailyMetricValue.Number(0.0), result.days[0].metrics["extra_number"]?.value)
        assertEquals(DailyMetricValue.Number(3.5), result.days[1].metrics["extra_number"]?.value)
        assertEquals("mm", result.metricDescriptors.single().unit)
        assertEquals(listOf("extra_number"), result.days.first().additionalMetrics.entries.map { it.descriptor.id })
        assertNull(result.days.first().metrics["time"])
        assertNull(result.days.first().metrics["elevation"])
    }

    @Test fun preservesTextCodesTimeAndUnknownFormatsWithoutInventedValues() = runTest {
        val result = assertIs<WeatherLoadResult.Success>(load(body(
            ",\"label\":[\"hello\",null],\"code\":[8,9],\"event\":[\"2025-08-01T06:00\",\"invalid\"],\"future\":[{},true]",
            ",\"code\":\"code\",\"event\":\"iso8601\"")))
        assertEquals(DailyMetricValue.Text("hello"), result.days[0].metrics["label"]?.value)
        assertEquals(DailyMetricValue.Code(8), result.days[0].metrics["code"]?.value)
        assertIs<DailyMetricValue.DateTime>(result.days[0].metrics["event"]?.value)
        assertEquals(DailyMetricValue.Uninterpretable, result.days[1].metrics["event"]?.value)
        assertEquals(DailyMetricValue.Uninterpretable, result.days[0].metrics["future"]?.value)
        assertNull(result.days[0].metrics["label"]?.descriptor?.unit)
    }

    @Test fun nullOnlyAndEmptyDateSeriesKeepTheirDescriptors() = runTest {
        val nulls = assertIs<WeatherLoadResult.Success>(load(body(",\"extra\":[null,null]")))
        assertEquals(DailyMetricKind.UNSPECIFIED, nulls.metricDescriptors.single().kind)
        assertEquals(DailyMetricValue.Missing, nulls.days.first().metrics["extra"]?.value)
        val empty = assertIs<WeatherLoadResult.Success>(load(body(",\"extra\":[]", dates = "")))
        assertTrue(empty.days.isEmpty())
        assertEquals("extra", empty.metricDescriptors.single().id)
        val nullArray = assertIs<WeatherLoadResult.Success>(load(body(",\"extra\":null")))
        assertEquals(DailyMetricValue.Missing, nullArray.days.last().metrics["extra"]?.value)
    }

    @Test fun rejectsMalformedAdditionalLengthsUnitsAndNonFiniteValues() = runTest {
        for (invalid in listOf(
            body(",\"extra\":[1]"), body(",\"extra\":[1,2,3]"),
            body(",\"extra\":[1e999,0]"), body(",\"extra\":[1,2]", ",\"extra\":42"),
            body(",\"extra\":[1,2]", ",\"extra\":\"\""),
        )) assertEquals(WeatherLoadResult.Failure(RetrievalError.MALFORMED_RESPONSE), load(invalid))
    }
}
