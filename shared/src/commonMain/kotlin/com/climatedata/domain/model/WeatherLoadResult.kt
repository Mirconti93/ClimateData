package com.climatedata.domain.model

import com.climatedata.domain.repository.WeatherWindow
import kotlinx.datetime.LocalDate

data class WeatherRequest(val location: Location, val window: WeatherWindow)
data class UnavailableWeatherWindow(val window: WeatherWindow, val status: CellStatus) {
    init { require(status == CellStatus.OUT_OF_COVERAGE || status == CellStatus.PENDING_PUBLICATION) }
}

sealed interface WeatherLoadResult {
    data class Success(val days: List<DailyWeather>, val provenance: DataProvenance,
        val unavailable: List<UnavailableWeatherWindow> = emptyList(),
        val metricDescriptors: List<DailyMetricDescriptor> = emptyList()) : WeatherLoadResult
    data class Failure(val error: RetrievalError, val availableThrough: LocalDate? = null,
        val unavailable: List<UnavailableWeatherWindow> = emptyList()) : WeatherLoadResult
    /** No provider/grid metadata is fabricated for an entirely unavailable window. */
    data class Unavailable(val windows: List<UnavailableWeatherWindow>) : WeatherLoadResult
}
