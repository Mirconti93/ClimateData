package com.climatedata.data.mapper

import com.climatedata.data.remote.GeocodingLocationDto
import com.climatedata.domain.model.GeoCoordinates
import com.climatedata.domain.model.Location

internal fun GeocodingLocationDto.toLocation(): Location {
    require(name.isNotBlank())
    GeoCoordinates(latitude, longitude) // Reject non-finite/out-of-range coordinates, never invent a fallback.
    return Location(id, name, latitude, longitude, timezone, admin1, country)
}
