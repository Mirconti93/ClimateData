package com.climatedata.domain.repository

import com.climatedata.domain.model.Location
import com.climatedata.domain.model.WeatherLoadResult
import kotlinx.datetime.LocalDate

/** Inclusive request window; provider coverage is handled separately by retrieval policy. */
data class WeatherWindow(val startDate: LocalDate, val endDate: LocalDate)

interface WeatherRepository {
    suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult
}
