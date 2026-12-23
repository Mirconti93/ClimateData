package com.climatedata

import com.climatedata.domain.model.*
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlin.test.*

class DailyMetricModelTest {
    private val date = LocalDate(2025, 8, 1)
    private val extra = DailyMetricDescriptor("daily_metric_extra", "mm", DailyMetricKind.NUMBER)
    private fun day(metrics: DailyMetrics = DailyMetrics()) = DailyWeather(date, -2.0, 0.0, 9.0, 999, metrics)

    @Test fun additionalMetricIsNotLimitedToKnownCatalog() {
        val metric = DailyMetric(extra, DailyMetricValue.Number(3.5))
        val day = day(DailyMetrics(listOf(metric)))
        assertEquals(5, day.metrics.entries.size)
        assertEquals(metric, day.metrics[extra.id])
        assertEquals("mm", day.metrics[extra.id]?.descriptor?.unit)
        assertEquals(date, day.date)
        assertEquals("daily_metric_extra", extra.sourceKey)
    }

    @Test fun knownAccessorsAndCopyUseOneCanonicalValue() {
        val original = day(DailyMetrics(listOf(DailyMetric(extra, DailyMetricValue.Number(1.0)))))
        assertEquals(DailyMetricValue.Number(-2.0), original.metrics[KnownDailyMetrics.minimum.id]?.value)
        assertEquals(DailyMetricValue.Number(0.0), original.metrics[KnownDailyMetrics.mean.id]?.value)
        assertEquals(DailyMetricValue.Number(9.0), original.metrics[KnownDailyMetrics.maximum.id]?.value)
        assertEquals(DailyMetricValue.Code(999), original.metrics[KnownDailyMetrics.weather.id]?.value)
        assertEquals(WeatherCondition.UNKNOWN, original.condition)
        val changed = original.copy(meanCelsius = 7.0, weatherCode = 0)
        assertEquals(DailyMetricValue.Number(7.0), changed.metrics[KnownDailyMetrics.mean.id]?.value)
        assertEquals(DailyMetricValue.Code(0), changed.metrics[KnownDailyMetrics.weather.id]?.value)
        assertEquals(original.additionalMetrics, changed.additionalMetrics)
        assertEquals(0.0, original.meanCelsius)
        assertEquals(5, changed.metrics.entries.map { it.descriptor.id }.toSet().size)
    }

    @Test fun missingZeroUnknownAndUninterpretableAreIndependent() {
        val missing = DailyWeather(date, 0.0, null, 10.0, null,
            DailyMetrics(listOf(DailyMetric(extra, DailyMetricValue.Uninterpretable))))
        assertEquals(DailyMetricValue.Number(0.0), missing.metrics[KnownDailyMetrics.minimum.id]?.value)
        assertEquals(DailyMetricValue.Missing, missing.metrics[KnownDailyMetrics.mean.id]?.value)
        assertEquals(DailyMetricValue.Number(10.0), missing.metrics[KnownDailyMetrics.maximum.id]?.value)
        assertEquals(DailyMetricValue.Missing, missing.metrics[KnownDailyMetrics.weather.id]?.value)
        assertEquals(DailyMetricValue.Uninterpretable, missing.metrics[extra.id]?.value)
        assertNull(missing.metrics["not_returned"])
        assertNull(missing.condition)
        assertNotEquals(missing.metrics[KnownDailyMetrics.weather.id]?.value,
            day().metrics[KnownDailyMetrics.weather.id]?.value)
    }

    @Test fun supportsTextCodeAndLocalDateTimeWithoutZoneInference() {
        val time = LocalDateTime(2025, 8, 1, 6, 12)
        val metrics = listOf(
            DailyMetric(DailyMetricDescriptor("extra_text", null, DailyMetricKind.TEXT), DailyMetricValue.Text("value")),
            DailyMetric(DailyMetricDescriptor("extra_code", "code", DailyMetricKind.CODE), DailyMetricValue.Code(88)),
            DailyMetric(DailyMetricDescriptor("extra_time", "iso8601", DailyMetricKind.LOCAL_DATE_TIME), DailyMetricValue.DateTime(time)),
            DailyMetric(extra, DailyMetricValue.Missing),
        )
        val result = day(DailyMetrics(metrics))
        for (metric in metrics) assertEquals(metric, result.metrics[metric.descriptor.id])
        assertEquals(time, (result.metrics["extra_time"]?.value as DailyMetricValue.DateTime).value)
        assertNull(result.metrics["extra_text"]?.descriptor?.unit)
    }

    @Test fun rejectsDuplicateAndShadowedMetricIds() {
        val value = DailyMetric(extra, DailyMetricValue.Number(1.0))
        assertFailsWith<IllegalArgumentException> { DailyMetrics(listOf(value, value)) }
        assertFailsWith<IllegalArgumentException> {
            DailyMetrics(listOf(value, value.copy(descriptor = extra.copy(unit = "cm"))))
        }
        for (known in listOf(KnownDailyMetrics.minimum, KnownDailyMetrics.mean, KnownDailyMetrics.maximum, KnownDailyMetrics.weather)) {
            assertFailsWith<IllegalArgumentException> {
                day(DailyMetrics(listOf(DailyMetric(known, DailyMetricValue.Missing))))
            }
        }
    }

    @Test fun rejectsInvalidDescriptorsTypesAndNonFiniteNumbers() {
        for (bad in listOf("", " ")) {
            assertFailsWith<IllegalArgumentException> { extra.copy(id = bad) }
            assertFailsWith<IllegalArgumentException> { extra.copy(sourceKey = bad) }
            assertFailsWith<IllegalArgumentException> { extra.copy(unit = bad) }
        }
        assertFailsWith<IllegalArgumentException> { DailyMetric(extra, DailyMetricValue.Text("not a number")) }
        assertFailsWith<IllegalArgumentException> {
            DailyMetric(extra.copy(kind = DailyMetricKind.CODE), DailyMetricValue.Number(2.0))
        }
        for (bad in listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY)) {
            assertFailsWith<IllegalArgumentException> { DailyMetricValue.Number(bad) }
        }
    }

    @Test fun collectionsOwnDefensiveCopiesAndHaveValueEquality() {
        val metric = DailyMetric(extra, DailyMetricValue.Number(2.0))
        val source = mutableListOf(metric)
        val metrics = DailyMetrics(source)
        source.clear()
        assertEquals(metric, metrics[extra.id])
        val view = metrics.entries
        if (view is MutableList<*>) {
            try { view.clear() } catch (_: UnsupportedOperationException) { }
        }
        assertEquals(listOf(metric), metrics.entries)
        assertEquals(DailyMetrics(listOf(metric)), metrics)
        assertEquals(DailyMetrics(listOf(metric)).hashCode(), metrics.hashCode())
        assertEquals(day(metrics), day(DailyMetrics(listOf(metric))))
        assertEquals(5, day(metrics).metrics.entries.size)
    }
}
