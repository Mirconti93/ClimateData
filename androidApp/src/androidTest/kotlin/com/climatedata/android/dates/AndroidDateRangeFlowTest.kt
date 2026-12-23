package com.climatedata.android.dates

import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.climatedata.android.MainActivity
import com.climatedata.android.presentation.*
import com.climatedata.android.query.PlatformUi
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.*
import com.climatedata.domain.usecase.*
import kotlin.time.Clock
import kotlin.time.Instant
import java.util.concurrent.atomic.AtomicInteger

/** Real native-calendar accessibility interactions; fixture setup is separate from date selection. */
class AndroidDateRangeFlowTest(private val instrumentation: Instrumentation) {
    private val ui = PlatformUi(instrumentation)
    private inner class Session(start: String, end: String, private val largeText: Boolean = false) : Application.ActivityLifecycleCallbacks {
        val calls = AtomicInteger()
        var creations = 0
        @Volatile var activity: MainActivity? = null
        lateinit var model: ClimateViewModel
        private val application = instrumentation.targetContext.applicationContext as Application
        private val factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                creations++
                val vm = ClimateViewModel(SearchLocations(object : LocationRepository {
                    override suspend fun search(name: String): LocationSearchResult {
                        calls.incrementAndGet(); return LocationSearchResult.Success(emptyList())
                    }
                }), ValidateComparisonQuery(object : Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }),
                    GetWeatherComparison(object : WeatherRepository {
                        override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult {
                            calls.incrementAndGet(); return WeatherLoadResult.Failure(RetrievalError.NETWORK)
                        }
                    }))
                vm.onIntent(ClimateIntent.SelectDateRange(start, end))
                @Suppress("UNCHECKED_CAST") return vm as T
            }
        }
        init {
            ui.prepare()
            application.registerActivityLifecycleCallbacks(this)
            instrumentation.startActivitySync(Intent(instrumentation.targetContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            ui.await { activity != null }
            ui.find("query_date_range")
        }
        override fun onActivityResumed(candidate: Activity) {
            if (candidate !is MainActivity || candidate === activity) return
            model = ViewModelProvider(candidate, factory)["date-range-test", ClimateViewModel::class.java]
            candidate.setContent {
                val state by model.state.collectAsStateWithLifecycle()
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, if (largeText) 1.6f else density.fontScale)) {
                    ClimateScreen(state, model::onIntent)
                }
            }
            activity = candidate
        }
        fun range(start: String, end: String) {
            ui.await { ui.main { model.state.value.draft.startDate == start && model.state.value.draft.endDate == end } }
            check(calls.get() == 0) { "Calendar operation caused network access" }
        }
        fun rotate() {
            val previous = activity
            val previousModel = model
            ui.main { requireNotNull(activity).requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            ui.await { activity !== previous }
            check(model === previousModel && creations == 1)
        }
        fun close() {
            application.unregisterActivityLifecycleCallbacks(this)
            ui.main { activity?.finish() }
        }
        override fun onActivityCreated(activity: Activity, state: Bundle?) {}
        override fun onActivityStarted(activity: Activity) {}
        override fun onActivityPaused(activity: Activity) {}
        override fun onActivityStopped(activity: Activity) {}
        override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) {}
        override fun onActivityDestroyed(activity: Activity) {}
    }
    private fun session(start: String, end: String, largeText: Boolean = false, block: (Session) -> Unit) {
        val session = Session(start, end, largeText)
        try { block(session) } finally { session.close() }
    }
    private fun day(iso: String) {
        val locale = instrumentation.targetContext.resources.configuration.locales[0]
        val format = java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMMEEEEd"), locale)
        format.timeZone = java.util.TimeZone.getTimeZone("UTC")
        val label = format.format(java.util.Date(requireNotNull(calendarMillis(iso))))
        fun target() = ui.allNodes().firstOrNull { it.isVisibleToUser && it.isClickable &&
            (it.text?.toString()?.endsWith(label) == true || it.contentDescription?.toString()?.endsWith(label) == true) }
        val trace = mutableListOf<String>()
        repeat(8) {
            // Accessibility updates are asynchronous after selection and scrolling. Do not
            // scroll again before the previous action has had a bounded chance to appear.
            repeat(10) {
                val node = target()
                if (node != null) {
                    check(node.performAction(AccessibilityNodeInfo.ACTION_CLICK)); ui.settle(); return
                }
                android.os.SystemClock.sleep(100)
            }
            val calendar = ui.find("query_date_range_calendar")
            val scroll = ui.nodes(calendar).firstOrNull { it.isScrollable }
            val scrolled = scroll?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) == true
            trace += "scroll=$scrolled texts=${ui.allNodes().mapNotNull { it.text }.take(12)}"
            if (!scrolled) ui.scrollForward()
            ui.settle()
        }
        error("Calendar day not selectable: $iso ($label); $trace")
    }
    private fun enabled(expected: Boolean) {
        ui.await {
            val button = ui.allNodes().firstOrNull { it.viewIdResourceName == "query_date_range_confirm" ||
                it.viewIdResourceName?.endsWith("/query_date_range_confirm") == true }
            ui.nodes(button).any { it.isVisibleToUser && it.isClickable && it.isEnabled == expected }
        }
    }

    fun confirmCancelBackAndReopen() = session("2025-08-01", "2025-08-30") { s ->
        ui.click("query_date_range"); day("2025-08-10"); enabled(false)
        s.range("2025-08-01", "2025-08-30")
        day("2025-08-15"); enabled(true); ui.click("query_date_range_confirm")
        s.range("2025-08-10", "2025-08-15")
        ui.click("query_date_range"); enabled(true); ui.click("query_date_range_confirm")
        s.range("2025-08-10", "2025-08-15")
        ui.click("query_date_range"); day("2025-08-20"); ui.click("query_date_range_cancel")
        s.range("2025-08-10", "2025-08-15")
        ui.click("query_date_range"); day("2025-08-21")
        instrumentation.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        ui.find("query_date_range"); s.range("2025-08-10", "2025-08-15")
        ui.await { ui.nodes(ui.find("query_date_range")).any { it.isFocused } }
    }

    fun singleDayLeapDayAndCrossYear() {
        session("2024-02-01", "2024-02-02") { s ->
            ui.click("query_date_range"); day("2024-02-29"); day("2024-02-29")
            enabled(true); ui.click("query_date_range_confirm"); s.range("2024-02-29", "2024-02-29")
        }
        session("2024-12-01", "2024-12-02") { s ->
            ui.click("query_date_range"); day("2024-12-31"); day("2025-01-02")
            enabled(true); ui.click("query_date_range_confirm"); s.range("2024-12-31", "2025-01-02")
        }
    }

    fun emptyDraftRotationAndLargeText() = session("", "", true) { s ->
        // Seed an initial month only; a blank draft itself must still open safely.
        ui.click("query_date_range"); enabled(false); ui.click("query_date_range_cancel"); s.range("", "")
        ui.main { s.model.onIntent(ClimateIntent.SelectDateRange("2024-02-01", "2024-02-02")) }
        ui.click("query_date_range"); day("2024-02-20"); enabled(false)
        s.rotate()
        enabled(false)
        // Full date assertion after restoration: confirming cannot silently revert to the old draft.
        day("2024-02-21"); enabled(true); ui.click("query_date_range_confirm")
        s.range("2024-02-20", "2024-02-21")
        ui.await { ui.nodes(ui.find("query_date_range")).any { it.isFocused } }
    }

    fun extremeYearsAreSelectable() {
        for (year in listOf("0001", "2101", "9999")) session("$year-08-01", "$year-08-02") { s ->
            ui.click("query_date_range"); day("$year-08-10"); day("$year-08-11")
            enabled(true); ui.click("query_date_range_confirm"); s.range("$year-08-10", "$year-08-11")
        }
    }
}
