package com.climatedata.android.comparison

import android.app.Instrumentation
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.SystemClock
import com.climatedata.android.MainActivity
import com.climatedata.android.presentation.*
import com.climatedata.android.query.PlatformUi
import com.climatedata.android.home.HomeTestGraph
import com.climatedata.domain.model.KnownDailyMetrics
import org.koin.androidx.viewmodel.ext.android.viewModel
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import kotlin.time.Instant
import kotlinx.coroutines.*
import kotlinx.datetime.LocalDate
import java.util.Collections

class AndroidComparisonFlowTest(private val instrumentation: Instrumentation) {
    private val ui = PlatformUi(instrumentation)
    private fun shownDate(iso: String) = java.time.LocalDate.parse(iso).format(java.time.format.DateTimeFormatter
        .ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).withLocale(instrumentation.targetContext.resources.configuration.locales[0]))
    private inner class Session(val largeText: Boolean = false) {
        val years = Collections.synchronizedList(mutableListOf<Int>())
        @Volatile var mode = "normal"
        val gate = CompletableDeferred<Unit>()
        var creations = 0
        init {
            HomeTestGraph.now = Instant.parse("2026-01-01T00:00:00Z")
            HomeTestGraph.weatherAnswer = { request ->
                val start = LocalDate.parse(requireNotNull(request.url.parameters["start_date"]))
                val end = LocalDate.parse(requireNotNull(request.url.parameters["end_date"]))
                years += start.year
                when {
                    mode == "limited" && start.year == 2024 -> respond("limited", HttpStatusCode.TooManyRequests, headersOf("Retry-After", "1"))
                    mode == "blocked" -> { gate.await(); respond(body(start, end), HttpStatusCode.OK) }
                    mode == "old" && start.year >= 2024 -> withContext(NonCancellable) { delay(6000); respond(body(start, end, "99"), HttpStatusCode.OK) }
                    else -> respond(body(start, end), HttpStatusCode.OK)
                }
            }
        }
        val graph get() = HomeTestGraph.graph
        var activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as MainActivity
        lateinit var model: ClimateViewModel
        init { ui.prepare(); attach() }
        private fun attach() {
            val current by activity.viewModel<ClimateViewModel>()
            if (!::model.isInitialized || current !== model) creations++
            model = current
            ui.find("query_search")
        }
        fun rotate(onRecreated: () -> Unit = {}) {
            val previous = model
            val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
            try {
                ui.main { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
                activity = checkNotNull(instrumentation.waitForMonitorWithTimeout(monitor, 10_000)) as MainActivity
                onRecreated()
                ui.settle(); attach()
                check(activity.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE)
                check(model === previous) { "Rotation recreated the query ViewModel" }
                check(creations == 1)
                check(!graph.isClosed)
            } finally { instrumentation.removeMonitor(monitor) }
        }
        fun close() {
            gate.complete(Unit)
            ui.main { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT; activity.finish() }
            HomeTestGraph.weatherAnswer = null
            check(!graph.isClosed)
        }
        private fun body(start: LocalDate, end: LocalDate, minimum: String = "0"): String {
            val days = (start.toEpochDays()..end.toEpochDays()).map { "\"${LocalDate.fromEpochDays(it)}\"" }
            fun values(value: String) = days.joinToString { value }
            val missing = mode == "missing"
            val extraUnits = if (start.year == 2024) "" else ",\"daily_extra\":\"mm\",\"daily_null\":\"mm\""
            val extraValues = if (start.year == 2024) "" else ",\"daily_extra\":[${values(if (missing) "null" else "11")}],\"daily_null\":[${values("null")}]"
            return """{"latitude":45.5,"longitude":9,"timezone":"Europe/Rome","daily_units":{"time":"iso8601","temperature_2m_min":"°C","temperature_2m_mean":"°C","temperature_2m_max":"°C","weather_code":"wmo code"$extraUnits},"daily":{"time":[${days.joinToString()}],"temperature_2m_min":[${values(if (missing) "null" else minimum)}],"temperature_2m_mean":[${values(if (missing || start.year == 2024) "null" else "2.5")}],"temperature_2m_max":[${values(if (missing) "null" else "8")}],"weather_code":[${values(if (missing || start.year == 2023) "null" else if (mode == "overcast") "3" else "999")}]$extraValues}}"""
        }
        fun select() {
            ui.edit("query_search", "Legnano"); ui.click("query_search_submit")
            ui.text("query_location_0", "Lombardia")
            instrumentation.uiAutomation.waitForIdle(100, 5000)
            ui.click("query_location_0")
            ui.await { ui.main { model.state.value.draft.location != null } }
        }
        fun fill(start: String = "2025-08-01", end: String = "2025-08-02", n: String = "1") {
            // Range-picker interaction is covered by the query UI suite; seed this comparison fixture.
            ui.main { model.onIntent(ClimateIntent.SelectDateRange(start, end)) }
            ui.edit("query_years", n)
            check(ui.main { model.state.value.draft.startDate == start && model.state.value.draft.endDate == end && model.state.value.draft.precedingYears == n })
        }
        fun metric(id: String) {
            val state = ui.main { model.state.value }
            val forward = state.metricCatalog.indexOfFirst { it.id == id } > state.metricCatalog.indexOfFirst { it.id == state.selectedMetricId }
            val calls = years.size
            ui.selectTab("comparison_metric_$id", forward)
            ui.await { ui.main { model.state.value.selectedMetricId == id } }
            ui.await { ui.nodes(ui.find("comparison_metric_$id")).any { it.refresh() && it.isSelected } }
            check(years.size == calls) { "Tab selection reloaded archive" }
        }
        fun onlyMetric(id: String, expected: String, offset: Int = 0) {
            metric(id)
            val bare = expected.substringAfter(": ", expected)
            ui.text("comparison_series_$offset", bare)
            val text = ui.nodes(ui.find("comparison_series_$offset")).mapNotNull { it.text }.joinToString()
            for (descriptor in ui.main { model.state.value.metricCatalog }) {
                check(!text.contains("${metricLabel(descriptor)}:")) { "Metric prefix visible: $text" }
                if (descriptor.id != id) check(!text.contains("${metricLabel(descriptor)}:")) { "Unselected metric visible: $text" }
            }
        }
        fun submit() { ui.click("query_submit") }
        fun finished() { ui.await { ui.main { model.state.value.snapshot != null && !model.state.value.comparisonLoading } } }
    }
    private fun session(largeText: Boolean = false, block: (Session) -> Unit) {
        val oldScale = instrumentation.targetContext.resources.configuration.fontScale
        fun fontScale(value: Float) {
            instrumentation.uiAutomation.executeShellCommand("settings put system font_scale $value").use {
                java.io.FileInputStream(it.fileDescriptor).bufferedReader().use { reader -> reader.readText() }
            }
            ui.settle()
        }
        var session: Session? = null
        try {
            if (largeText) {
                fontScale(1.6f)
                ui.await { instrumentation.targetContext.resources.configuration.fontScale >= 1.5f }
            }
            session = Session(largeText)
            block(session)
        } finally {
            session?.close()
            if (largeText) fontScale(oldScale)
        }
    }

    fun valuesPaginationAndAttributionsWithLargeText() = session(largeText = true) { s ->
        s.select(); s.fill(n = "20"); s.submit(); s.finished()
        check(ui.main { s.model.state.value.snapshot?.isPartial } == true) { "Expected partial snapshot: ${ui.main { s.model.state.value.snapshot }}" }
        ui.text("comparison_status", "Risultati parziali")
        ui.text("comparison_series_0", "Riferimento 2025")
        check(ui.main { s.model.state.value.selectedMetricId } == KnownDailyMetrics.mean.id)
        s.onlyMetric(KnownDailyMetrics.mean.id, "Temperatura media: 2.5 °C")
        ui.text("comparison_series_1", "non disponibile")
        s.onlyMetric(KnownDailyMetrics.minimum.id, "Temperatura minima: 0.0 °C")
        s.onlyMetric(KnownDailyMetrics.maximum.id, "Temperatura massima: 8.0 °C")
        s.onlyMetric(KnownDailyMetrics.weather.id, "Meteo: sconosciuta")
        ui.text("comparison_series_2", "non disponibile")
        s.onlyMetric("daily_null", "daily_null: non disponibile")
        s.onlyMetric("daily_extra", "daily_extra: 11.0 mm")
        ui.text("comparison_series_1", "non disponibile")
        ui.text("comparison_year_page", "Serie 1-20 di 21")
        ui.click("comparison_next_years"); ui.text("comparison_year_page", "Serie 21-21 di 21")
        ui.text("comparison_series_20", "Storico 2005")
        ui.click("comparison_next_day"); ui.text("comparison_series_20", shownDate("2005-08-02"))
        ui.click("comparison_previous_day"); ui.click("comparison_previous_years")
        ui.text("comparison_series_0", shownDate("2025-08-01"))
        val retained = ui.main { s.model.state.value }
        ui.click("home_information"); ui.click("information_return")
        check(ui.main { s.model.state.value } == retained)
        ui.text("comparison_series_0", "11.0 mm")
        ui.text("comparison_source", "rianalisi su griglia")
        for (i in WEATHER_ATTRIBUTIONS.indices) {
            val node = ui.find("comparison_source_$i")
            check(ui.nodes(node).any { it.isClickable })
            check(ui.nodes(node).any { it.contentDescription?.contains(WEATHER_ATTRIBUTIONS[i].second) == true })
        }
        ui.text("comparison_privacy", "coordinate sono inviati a Open-Meteo")
        check(s.years.size == 21)
    }

    fun partialRetryKeepsSubmittedQueryAndSuccessfulValues() = session { s ->
        s.mode = "limited"; s.select(); s.fill(); s.submit(); s.finished()
        ui.text("comparison_errors", "limite temporaneo")
        s.onlyMetric(KnownDailyMetrics.minimum.id, "Temperatura minima: 0.0 °C")
        ui.text("comparison_series_1", "Recupero non riuscito")
        val previous = s.years.size
        ui.edit("query_search", "Tokyo"); ui.edit("query_years", "2")
        s.mode = "normal"; ui.click("comparison_retry"); s.finished()
        ui.text("query_validated", "Legnano")
        ui.text("comparison_series_1", "Storico 2024")
        check(ui.main { s.model.state.value.selectedMetricId } == KnownDailyMetrics.minimum.id)
        ui.text("comparison_series_1", "0.0 °C")
        check(s.years.size == previous + 1)
        check(s.years.last() == 2024)
        check(ui.main { s.model.state.value.snapshot?.query?.precedingYears } == 1)
        check(ui.main { s.model.state.value.draft.searchName } == "Tokyo")
    }

    fun rotationPreservesViewModelGraphAndInFlightQuery() = session { s ->
        s.mode = "blocked"; s.select(); s.fill(); s.submit()
        ui.await { s.years.size == 2 }
        ui.text("comparison_status", "Caricamento")
        check(ui.find("comparison_status").liveRegion == 1)
        s.metric(KnownDailyMetrics.maximum.id)
        check(ui.main { s.model.state.value.comparisonLoading })
        s.rotate { s.gate.complete(Unit) }
        check(ui.main { s.model.state.value.selectedMetricId } == KnownDailyMetrics.maximum.id)
        s.finished()
        ui.text("query_validated", "2025-08-01")
        ui.text("comparison_series_0", "Riferimento 2025")
        s.onlyMetric("daily_extra", "daily_extra: 11.0 mm")
        check(s.years.size == 2)
        check(s.creations == 1)
        check(!s.graph.isClosed)
    }

    fun oldResponseCannotReplaceNewComparison() = session { s ->
        s.mode = "old"; s.select(); s.fill(); s.submit()
        ui.await { s.years.size == 2 }
        s.mode = "normal"; s.fill("2022-01-01", "2022-01-02"); s.submit(); s.finished()
        s.gate.complete(Unit); SystemClock.sleep(300)
        ui.text("query_validated", "2022-01-01")
        ui.text("comparison_series_0", shownDate("2022-01-01"))
        s.onlyMetric(KnownDailyMetrics.minimum.id, "Temperatura minima: 0.0 °C")
        check(ui.main { s.model.state.value.snapshot?.query?.startDate?.year } == 2022)
    }

    fun compactDatesValuesAndHeading() = session { s ->
        s.mode = "overcast"; s.select(); s.fill(); s.submit(); s.finished()
        ui.text("comparison_metric_heading", "Temperatura media")
        s.onlyMetric(KnownDailyMetrics.weather.id, "coperto")
        ui.text("comparison_metric_heading", "Meteo")
        val row = ui.find("comparison_series_0")
        val visible = ui.nodes(row).mapNotNull { it.text }.joinToString()
        check(visible.contains(shownDate("2025-08-01")))
        check(visible.contains("coperto"))
        check(!visible.contains("Meteo:")); check(!visible.contains("Riferimento 2025")); check(!visible.contains("Storico"))
        check(ui.nodes(row).any { it.contentDescription?.contains("Meteo") == true })
        s.onlyMetric("daily_extra", "11.0 mm")
        ui.text("comparison_metric_heading", "daily_extra")
    }

    fun compactPaginationWithChevrons() = session(largeText = true) { s ->
        s.select(); s.fill(n = "20"); s.submit(); s.finished()
        fun arrow(tag: String, expected: Boolean) {
            val node = ui.find(tag)
            check(ui.nodes(node).any { it.isClickable && it.isEnabled == expected })
        }
        ui.text("comparison_year_page", "Serie 1-20 di 21")
        arrow("comparison_previous_years", false); arrow("comparison_next_years", true)
        val left = android.graphics.Rect().also { ui.find("comparison_previous_years").getBoundsInScreen(it) }
        val label = android.graphics.Rect().also { ui.find("comparison_year_page").getBoundsInScreen(it) }
        val right = android.graphics.Rect().also { ui.find("comparison_next_years").getBoundsInScreen(it) }
        check(left.right <= label.left && label.right <= right.left)
        check(ui.nodes(ui.find("comparison_previous_years")).any { it.contentDescription == "Pagina precedente" })
        check(ui.nodes(ui.find("comparison_next_years")).any { it.contentDescription == "Pagina successiva" })
        s.metric("daily_extra")
        val calls = s.years.size
        ui.click("comparison_next_years"); ui.text("comparison_year_page", "Serie 21-21 di 21")
        ui.text("comparison_series_20", shownDate("2005-08-01"))
        arrow("comparison_next_years", false); arrow("comparison_previous_years", true)
        val retained = ui.main { s.model.state.value }
        s.rotate()
        ui.text("comparison_year_page", "Serie 21-21 di 21")
        check(ui.main { s.model.state.value } == retained)
        ui.click("home_information"); ui.text("information_title", "Informazioni tecniche"); ui.click("information_return")
        check(ui.main { s.model.state.value } == retained)
        ui.click("comparison_previous_years"); ui.text("comparison_year_page", "Serie 1-20 di 21")
        check(s.years.size == calls)
    }

    fun compactCrossYearAndLeapDay() = session { s ->
        s.select(); s.fill("2024-12-31", "2025-01-02"); s.submit(); s.finished()
        ui.text("comparison_series_1", shownDate("2023-12-31"))
        ui.click("comparison_next_day"); ui.click("comparison_next_day")
        ui.text("comparison_series_1", shownDate("2024-01-02"))
        s.fill("2024-02-29", "2024-02-29"); s.submit(); s.finished()
        ui.text("comparison_series_1", "data nominale")
        ui.text("comparison_series_1", "Giorno non applicabile")
        val previous = ui.find("comparison_previous_years")
        val next = ui.find("comparison_next_years")
        check(ui.nodes(previous).none { it.isEnabled && it.isClickable })
        check(ui.nodes(next).none { it.isEnabled && it.isClickable })
    }

    fun coverageLeapDayAndPendingPublicationRemainExplicit() = session { s ->
        s.select(); s.fill("1939-08-01", "1939-08-02"); s.submit(); s.finished()
        ui.text("comparison_series_0", "Fuori copertura ERA5")
        check(s.years.isEmpty())
        s.fill("2024-02-29", "2024-02-29"); s.submit(); s.finished()
        ui.text("comparison_series_1", "Giorno non applicabile")
        check(s.years.size == 1)
        s.mode = "missing"; s.fill("2025-12-30", "2025-12-31"); s.submit(); s.finished()
        ui.text("comparison_series_0", "possibile ritardo di pubblicazione")
        ui.text("comparison_series_0", "non disponibile")
    }
}
