package com.climatedata.data.mapper

import com.climatedata.data.remote.ArchiveResponseDto
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.WeatherWindow
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

internal fun ArchiveResponseDto.toWeather(location: Location, window: WeatherWindow, retrievedAt: Instant): WeatherLoadResult.Success {
    require(!error)
    require(timezone == location.timeZoneId)
    require(daily_units.time == "iso8601")
    fun checkArray(values: List<*>?, unit: String?, expectedUnit: String) {
        require(values == null || values.size == daily.time.size)
        require(if (values != null) unit == expectedUnit else unit == null || unit == expectedUnit)
    }
    checkArray(daily.temperature_2m_min, daily_units.temperature_2m_min, "°C")
    checkArray(daily.temperature_2m_mean, daily_units.temperature_2m_mean, "°C")
    checkArray(daily.temperature_2m_max, daily_units.temperature_2m_max, "°C")
    checkArray(daily.weather_code, daily_units.weather_code, "wmo code")
    val dates = daily.time.map { text ->
        require(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}").matches(text))
        LocalDate.parse(text).also { require(it.year in 1..9999 && it >= window.startDate && it <= window.endDate) }
    }
    require(dates.distinct().size == dates.size)
    val columns = additionalColumns()
    val days = dates.mapIndexed { index, date ->
        DailyWeather(date, daily.temperature_2m_min?.get(index), daily.temperature_2m_mean?.get(index),
            daily.temperature_2m_max?.get(index), daily.weather_code?.get(index),
            DailyMetrics(columns.map { DailyMetric(it.descriptor, it.values[index]) }))
    }
    return WeatherLoadResult.Success(days, DataProvenance(
        WeatherSource.OPEN_METEO, WeatherDataset.ERA5, DatasetNature.REANALYSIS,
        GeoCoordinates(location.latitude, location.longitude), GeoCoordinates(latitude, longitude), timezone, retrievedAt,
    ), metricDescriptors = columns.map { it.descriptor })
}
