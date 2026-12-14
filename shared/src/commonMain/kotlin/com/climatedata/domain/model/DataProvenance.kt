package com.climatedata.domain.model

import kotlin.time.Instant

enum class WeatherSource { OPEN_METEO }
enum class WeatherDataset { ERA5 }
enum class DatasetNature { REANALYSIS }

data class GeoCoordinates(val latitude: Double, val longitude: Double) {
    init {
        require(latitude.isFinite() && latitude in -90.0..90.0)
        require(longitude.isFinite() && longitude in -180.0..180.0)
    }
}

/** Explicit provider metadata: grid coordinates are not a local weather station. */
data class DataProvenance(
    val source: WeatherSource,
    val dataset: WeatherDataset,
    val nature: DatasetNature,
    val requestedCoordinates: GeoCoordinates,
    val gridCoordinates: GeoCoordinates,
    val timeZoneId: String,
    val retrievedAt: Instant,
) {
    init { require(timeZoneId.isNotBlank()) }
}
