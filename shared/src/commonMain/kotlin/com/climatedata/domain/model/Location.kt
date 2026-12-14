package com.climatedata.domain.model

/** Provider location; absent/unsupported time zones must be validated, never defaulted. */
data class Location(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String?,
    val region: String? = null,
    val country: String? = null,
)
