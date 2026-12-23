package com.climatedata.data.mapper

import com.climatedata.data.remote.ArchiveResponseDto
import com.climatedata.domain.model.*
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.json.*

internal data class DailyMetricColumn(val descriptor: DailyMetricDescriptor, val values: List<DailyMetricValue>)

/** Only daily series become metrics: scalar metadata and the time axis are not series. */
internal fun ArchiveResponseDto.additionalColumns(): List<DailyMetricColumn> = extraDaily.mapNotNull { (id, raw) ->
    if (raw !is JsonArray && raw != JsonNull) return@mapNotNull null
    val array = if (raw == JsonNull) List(daily.time.size) { JsonNull } else raw.jsonArray
    require(array.size == daily.time.size)
    val unitRaw = extraUnits[id]
    require(unitRaw == null || unitRaw == JsonNull || unitRaw is JsonPrimitive && unitRaw.isString)
    val unit = unitRaw?.takeUnless { it == JsonNull }?.jsonPrimitive?.content
    for (value in array) {
        if (value is JsonPrimitive && !value.isString) value.doubleOrNull?.let { require(it.isFinite()) }
    }
    val nonNull = array.filter { it != JsonNull }
    val kind = when {
        unit == "iso8601" -> DailyMetricKind.LOCAL_DATE_TIME
        unit == "wmo code" || unit == "code" -> DailyMetricKind.CODE
        nonNull.isEmpty() -> DailyMetricKind.UNSPECIFIED
        nonNull.all { it is JsonPrimitive && !it.isString && it.doubleOrNull != null } -> DailyMetricKind.NUMBER
        nonNull.all { it is JsonPrimitive && it.isString } -> DailyMetricKind.TEXT
        else -> DailyMetricKind.UNSPECIFIED
    }
    val descriptor = DailyMetricDescriptor(id, unit, kind)
    val values = array.map { value ->
        if (value == JsonNull) DailyMetricValue.Missing
        else when (kind) {
            DailyMetricKind.NUMBER -> {
                val number = value.jsonPrimitive.double
                require(number.isFinite())
                DailyMetricValue.Number(number)
            }
            DailyMetricKind.TEXT -> DailyMetricValue.Text(value.jsonPrimitive.content)
            DailyMetricKind.CODE -> (value as? JsonPrimitive)?.takeUnless { it.isString }?.intOrNull
                ?.let { DailyMetricValue.Code(it) } ?: DailyMetricValue.Uninterpretable
            DailyMetricKind.LOCAL_DATE_TIME -> (value as? JsonPrimitive)?.takeIf { it.isString }?.content
                ?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }
                ?.let { DailyMetricValue.DateTime(it) } ?: DailyMetricValue.Uninterpretable
            DailyMetricKind.UNSPECIFIED -> DailyMetricValue.Uninterpretable
        }
    }
    DailyMetricColumn(descriptor, values)
}
