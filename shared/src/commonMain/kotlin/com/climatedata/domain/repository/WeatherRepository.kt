package com.climatedata.domain.repository

import com.climatedata.domain.model.Location
import kotlinx.datetime.LocalDate

/** Minimal request contract for validation spies; response semantics arrive with weather/data. */
data class WeatherWindow(val startDate: LocalDate, val endDate: LocalDate)

interface WeatherRepository {
    suspend fun load(location: Location, window: WeatherWindow)
}
