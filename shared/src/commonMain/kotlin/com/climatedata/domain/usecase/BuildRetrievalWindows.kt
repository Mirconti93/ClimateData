package com.climatedata.domain.usecase

import com.climatedata.domain.model.*
import com.climatedata.domain.repository.WeatherWindow
import kotlinx.datetime.LocalDate

/** ERA5 only: coordinates/timezone/model form the deduplication key, not the display name. */
class BuildRetrievalWindows {
    private data class Key(val latitude: Double, val longitude: Double, val zone: String?, val model: WeatherDataset = WeatherDataset.ERA5)

    /** Union ranges before chunking; no enumeration of individual days or N×days matrix. */
    fun execute(requests: Sequence<WeatherRequest>): Sequence<WeatherRequest> {
        val groups = requests.toList().groupBy { Key(it.location.latitude, it.location.longitude, it.location.timeZoneId) }
        return sequence {
            for (group in groups.values) {
                val ranges = group.map { it.window }.sortedBy { it.startDate }
                var merged: WeatherWindow? = null
                suspend fun SequenceScope<WeatherRequest>.chunks(window: WeatherWindow) {
                    var first = window.startDate.toEpochDays()
                    val last = window.endDate.toEpochDays()
                    while (first <= last) {
                        val end = minOf(first + 365, last)
                        yield(WeatherRequest(group.first().location, WeatherWindow(LocalDate.fromEpochDays(first), LocalDate.fromEpochDays(end))))
                        first = end + 1
                    }
                }
                for (range in ranges) {
                    require(range.startDate <= range.endDate)
                    val previous = merged
                    if (previous != null && range.startDate.toEpochDays() <= previous.endDate.toEpochDays() + 1) {
                        merged = WeatherWindow(previous.startDate, maxOf(previous.endDate, range.endDate))
                    } else {
                        if (previous != null) chunks(previous)
                        merged = range
                    }
                }
                merged?.let { chunks(it) }
            }
        }
    }
}
