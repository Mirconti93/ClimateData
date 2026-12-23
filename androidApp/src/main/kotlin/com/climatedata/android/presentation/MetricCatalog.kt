package com.climatedata.android.presentation

import com.climatedata.domain.model.DailyMetricDescriptor
import com.climatedata.domain.model.KnownDailyMetrics
import com.climatedata.domain.model.reconcile

/** Required request variables remain selectable even when a response contains no values. */
internal fun initialMetricCatalog(): List<DailyMetricDescriptor> = listOf(
    KnownDailyMetrics.mean, KnownDailyMetrics.maximum, KnownDailyMetrics.minimum, KnownDailyMetrics.weather,
)

/** Query-scoped union: never drop discovered IDs on a later partial snapshot. */
internal fun mergeMetricCatalog(previous: List<DailyMetricDescriptor>, received: List<DailyMetricDescriptor>): List<DailyMetricDescriptor> {
    val byId = linkedMapOf<String, DailyMetricDescriptor>()
    for (descriptor in previous + received) {
        byId[descriptor.id] = byId[descriptor.id]?.reconcile(descriptor) ?: descriptor
    }
    val order = initialMetricCatalog().mapIndexed { index, descriptor -> descriptor.id to index }.toMap()
    return byId.values.sortedWith(compareBy<DailyMetricDescriptor> { order[it.id] ?: order.size }.thenBy { it.id })
}
