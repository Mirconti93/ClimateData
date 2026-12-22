package com.climatedata.data.remote

import kotlinx.serialization.Serializable

@Serializable
internal data class GeocodingResponseDto(
    val results: List<GeocodingLocationDto>? = null,
    val error: Boolean = false,
)

@Serializable
internal data class GeocodingLocationDto(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val timezone: String? = null,
    val admin1: String? = null,
    val country: String? = null,
)
