package com.climatedata.data.remote

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

/** JSON numeric strings/booleans are not measurements, even if a decoder could coerce them. */
internal fun decodeArchive(json: Json, body: String): ArchiveResponseDto {
    val root = json.parseToJsonElement(body).jsonObject
    fun number(value: JsonElement) {
        require(value is JsonPrimitive && !value.isString && value.doubleOrNull?.isFinite() == true)
    }
    root["latitude"]?.let(::number)
    root["longitude"]?.let(::number)
    val daily = root["daily"]?.jsonObject
    for (field in listOf("temperature_2m_min", "temperature_2m_mean", "temperature_2m_max", "weather_code")) {
        val values = daily?.get(field)
        if (values != null && values != JsonNull) {
            for (value in values.jsonArray) if (value != JsonNull) number(value)
        }
    }
    val known = setOf("time", "temperature_2m_min", "temperature_2m_mean", "temperature_2m_max", "weather_code")
    return json.decodeFromJsonElement<ArchiveResponseDto>(root).copy(
        extraDaily = daily.orEmpty().filterKeys { it !in known },
        extraUnits = root["daily_units"]?.jsonObject.orEmpty().filterKeys { it !in known },
    )
}

@Serializable
internal data class ArchiveResponseDto(
    val latitude: Double,
    val longitude: Double,
    val timezone: String,
    val daily_units: ArchiveUnitsDto,
    val daily: ArchiveDailyDto,
    val error: Boolean = false,
    @kotlinx.serialization.Transient val extraDaily: Map<String, JsonElement> = emptyMap(),
    @kotlinx.serialization.Transient val extraUnits: Map<String, JsonElement> = emptyMap(),
)

@Serializable
internal data class ArchiveUnitsDto(
    val time: String,
    val temperature_2m_min: String? = null,
    val temperature_2m_mean: String? = null,
    val temperature_2m_max: String? = null,
    val weather_code: String? = null,
)

@Serializable
internal data class ArchiveDailyDto(
    val time: List<String>,
    val temperature_2m_min: List<Double?>? = null,
    val temperature_2m_mean: List<Double?>? = null,
    val temperature_2m_max: List<Double?>? = null,
    val weather_code: List<Int?>? = null,
)
