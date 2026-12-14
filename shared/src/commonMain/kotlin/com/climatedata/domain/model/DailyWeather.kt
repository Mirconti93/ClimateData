package com.climatedata.domain.model

import kotlinx.datetime.LocalDate

/** Provider daily values in Celsius; no interpolation or inferred mean. */
data class DailyWeather(
    val date: LocalDate,
    val minimumCelsius: Double?,
    val meanCelsius: Double?,
    val maximumCelsius: Double?,
    val weatherCode: Int?,
) {
    init {
        require(minimumCelsius == null || minimumCelsius.isFinite())
        require(meanCelsius == null || meanCelsius.isFinite())
        require(maximumCelsius == null || maximumCelsius.isFinite())
    }
    val condition: WeatherCondition? get() = WeatherCondition.fromWmoCode(weatherCode)
    val minimum: WeatherCell<Double> get() = WeatherCell.measurement(minimumCelsius)
    val mean: WeatherCell<Double> get() = WeatherCell.measurement(meanCelsius)
    val maximum: WeatherCell<Double> get() = WeatherCell.measurement(maximumCelsius)
    val weatherCondition: WeatherCell<WeatherCondition> get() = WeatherCell.measurement(condition)
}
