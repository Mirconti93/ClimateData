package com.climatedata.domain.model

import kotlinx.datetime.LocalDate

/** Provider daily values in Celsius; no interpolation or inferred mean. */
data class DailyWeather(
    val date: LocalDate,
    val minimumCelsius: Double?,
    val meanCelsius: Double?,
    val maximumCelsius: Double?,
    val weatherCode: Int?,
    val additionalMetrics: DailyMetrics = DailyMetrics(),
) {
    init {
        require(minimumCelsius == null || minimumCelsius.isFinite())
        require(meanCelsius == null || meanCelsius.isFinite())
        require(maximumCelsius == null || maximumCelsius.isFinite())
        require(additionalMetrics.entries.none { it.descriptor.id in KnownDailyMetrics.ids }) {
            "Known metrics must use their canonical DailyWeather fields"
        }
    }

    /** Known values have exactly one source: copy(weatherCode = ...) cannot leave a stale catalog. */
    val metrics: DailyMetrics get() {
        fun temperature(descriptor: DailyMetricDescriptor, value: Double?) =
            DailyMetric(descriptor, value?.let { DailyMetricValue.Number(it) } ?: DailyMetricValue.Missing)
        return DailyMetrics(listOf(
            temperature(KnownDailyMetrics.minimum, minimumCelsius),
            temperature(KnownDailyMetrics.mean, meanCelsius),
            temperature(KnownDailyMetrics.maximum, maximumCelsius),
            DailyMetric(KnownDailyMetrics.weather, weatherCode?.let { DailyMetricValue.Code(it) } ?: DailyMetricValue.Missing),
        ) + additionalMetrics.entries)
    }

    val condition: WeatherCondition? get() = WeatherCondition.fromWmoCode(weatherCode)
    val minimum: WeatherCell<Double> get() = WeatherCell.measurement(minimumCelsius)
    val mean: WeatherCell<Double> get() = WeatherCell.measurement(meanCelsius)
    val maximum: WeatherCell<Double> get() = WeatherCell.measurement(maximumCelsius)
    val weatherCondition: WeatherCell<WeatherCondition> get() = WeatherCell.measurement(condition)
}
