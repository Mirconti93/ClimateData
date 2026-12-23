package com.climatedata.domain.model

import kotlinx.datetime.LocalDateTime

/** Open metric identity: provider additions do not require new enum members. */
data class DailyMetricDescriptor(
    val id: String,
    val unit: String?,
    val kind: DailyMetricKind,
    val sourceKey: String = id,
) {
    init {
        require(id.isNotBlank())
        require(sourceKey.isNotBlank())
        require(unit == null || unit.isNotBlank())
    }
}

enum class DailyMetricKind { NUMBER, TEXT, CODE, LOCAL_DATE_TIME, UNSPECIFIED }

/** No inferred values, UI labels, raw JSON or implicit device-zone conversion. */
sealed interface DailyMetricValue {
    data class Number(val value: Double) : DailyMetricValue {
        init { require(value.isFinite()) }
    }
    data class Text(val value: String) : DailyMetricValue
    data class Code(val value: Int) : DailyMetricValue
    data class DateTime(val value: LocalDateTime) : DailyMetricValue
    data object Missing : DailyMetricValue
    data object Uninterpretable : DailyMetricValue
}

data class DailyMetric(val descriptor: DailyMetricDescriptor, val value: DailyMetricValue) {
    init {
        require(when (value) {
            is DailyMetricValue.Number -> descriptor.kind == DailyMetricKind.NUMBER
            is DailyMetricValue.Text -> descriptor.kind == DailyMetricKind.TEXT
            is DailyMetricValue.Code -> descriptor.kind == DailyMetricKind.CODE
            is DailyMetricValue.DateTime -> descriptor.kind == DailyMetricKind.LOCAL_DATE_TIME
            DailyMetricValue.Missing, DailyMetricValue.Uninterpretable -> true
        }) { "Metric value does not match its descriptor" }
    }
}

/** Owns a defensive copy; neither input lists nor returned views can mutate this value. */
class DailyMetrics(metrics: Iterable<DailyMetric> = emptyList()) {
    private val byId: Map<String, DailyMetric> = buildMap {
        for (metric in metrics) {
            require(metric.descriptor.id !in this) { "Duplicate metric ID: ${metric.descriptor.id}" }
            put(metric.descriptor.id, metric)
        }
    }
    val entries: List<DailyMetric> get() = byId.values.toList()
    operator fun get(id: String): DailyMetric? = byId[id]
    override fun equals(other: Any?): Boolean = other is DailyMetrics && byId == other.byId
    override fun hashCode(): Int = byId.hashCode()
    override fun toString(): String = "DailyMetrics($byId)"
}

/** Resolve only absent metadata; conflicting known metadata must not be combined. */
fun DailyMetricDescriptor.reconcile(other: DailyMetricDescriptor): DailyMetricDescriptor {
    require(id == other.id && sourceKey == other.sourceKey)
    require(unit == null || other.unit == null || unit == other.unit)
    require(kind == DailyMetricKind.UNSPECIFIED || other.kind == DailyMetricKind.UNSPECIFIED || kind == other.kind)
    return copy(unit = unit ?: other.unit, kind = if (kind == DailyMetricKind.UNSPECIFIED) other.kind else kind)
}

/** Known descriptors are conveniences, not a whitelist for the catalog. */
object KnownDailyMetrics {
    val minimum = DailyMetricDescriptor("temperature_2m_min", "°C", DailyMetricKind.NUMBER)
    val mean = DailyMetricDescriptor("temperature_2m_mean", "°C", DailyMetricKind.NUMBER)
    val maximum = DailyMetricDescriptor("temperature_2m_max", "°C", DailyMetricKind.NUMBER)
    val weather = DailyMetricDescriptor("weather_code", "wmo code", DailyMetricKind.CODE)
    internal val ids = setOf(minimum.id, mean.id, maximum.id, weather.id)
}
