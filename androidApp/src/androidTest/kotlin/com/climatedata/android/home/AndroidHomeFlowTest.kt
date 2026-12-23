package com.climatedata.android.home

import android.app.Instrumentation
import android.content.Intent
import android.content.pm.ActivityInfo
import androidx.lifecycle.ViewModelProvider
import com.climatedata.android.MainActivity
import com.climatedata.android.presentation.ClimateViewModel
import com.climatedata.android.query.PlatformUi
import org.koin.androidx.viewmodel.ext.android.viewModel
import android.view.accessibility.AccessibilityNodeInfo
import java.time.LocalDate
import java.time.ZoneOffset

/** Tests the production MainActivity content; never calls setContent or injects UI state. */
class AndroidHomeFlowTest(private val instrumentation: Instrumentation) {
    private val ui = PlatformUi(instrumentation)
    private fun session(block: (MainActivity, ClimateViewModel) -> Unit) {
        HomeTestGraph.calls.set(0)
        ui.prepare()
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as MainActivity
        val model by activity.viewModel<ClimateViewModel>()
        try {
            ui.find("query_search"); ui.find("home_information")
            check(HomeTestGraph.calls.get() == 0)
            block(activity, model)
        } finally { ui.main { if (!activity.isDestroyed) activity.finish() } }
    }
    private fun back() {
        check(instrumentation.uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK))
        ui.settle()
    }
    private fun configureAndSubmit(model: ClimateViewModel) {
        ui.edit("query_search", "Legnano"); ui.click("query_search_submit")
        ui.text("query_location_0", "Legnano"); ui.click("query_location_0")
        val date = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1)
        val locale = instrumentation.targetContext.resources.configuration.locales[0]
        val formatter = java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMMEEEEd"), locale)
        formatter.timeZone = java.util.TimeZone.getTimeZone("UTC")
        val label = formatter.format(java.util.Date(date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()))
        ui.click("query_date_range")
        repeat(2) {
            fun node() = ui.allNodes().firstOrNull { it.isClickable && it.isVisibleToUser &&
                (it.text?.toString()?.endsWith(label) == true || it.contentDescription?.toString()?.endsWith(label) == true) }
            ui.await { node() != null }
            check(requireNotNull(node()).performAction(AccessibilityNodeInfo.ACTION_CLICK)); ui.settle()
        }
        ui.click("query_date_range_confirm"); ui.edit("query_years", "1"); ui.click("query_submit")
        ui.await { ui.main { model.state.value.snapshot != null && !model.state.value.comparisonLoading } }
        ui.text("query_validated", date.toString())
        check(HomeTestGraph.calls.get() == 3) // one geocoding + two annual archive windows
    }

    fun initialHomeValidationAndSystemBack() = session { activity, model ->
        ui.find("query_date_range"); ui.find("query_years"); ui.click("query_submit")
        ui.text("query_location_error", "Seleziona una località")
        check(HomeTestGraph.calls.get() == 0)
        check(ui.main { model.state.value.submittedQuery } == null)
        back()
        ui.await { activity.isFinishing || activity.isDestroyed }
    }

    fun informationReturnPreservesDraftAndResults() = session { _, model ->
        configureAndSubmit(model)
        val submitted = ui.main { model.state.value.submittedQuery }
        val snapshot = ui.main { model.state.value.snapshot }
        ui.edit("query_years", "2") // unsent draft must not relabel or reload submitted data
        ui.click("home_information"); ui.text("information_title", "Informazioni tecniche")
        check(ui.allNodes().any { it.text?.contains("Vertical slice iniziale") == true })
        ui.click("information_return")
        ui.find("query_search")
        check(ui.main { model.state.value.draft.precedingYears } == "2")
        check(ui.main { model.state.value.submittedQuery } == submitted)
        check(ui.main { model.state.value.snapshot } === snapshot)
        check(HomeTestGraph.calls.get() == 3)
        ui.click("home_information")
        ui.text("information_title", "Informazioni tecniche")
        back(); ui.find("query_search")
        check(HomeTestGraph.calls.get() == 3)
    }

    fun rotationPreservesInformationRouteAndQuery() = session { original, model ->
        configureAndSubmit(model)
        val state = ui.main { model.state.value }
        ui.click("home_information")
        val monitor = instrumentation.addMonitor(MainActivity::class.java.name, null, false)
        var rotated: MainActivity? = null
        try {
            ui.main { original.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            val recreated = checkNotNull(instrumentation.waitForMonitorWithTimeout(monitor, 10_000)) as MainActivity
            rotated = recreated
            ui.text("information_title", "Informazioni tecniche")
            val current by recreated.viewModel<ClimateViewModel>()
            check(current === model)
            back(); ui.find("query_search")
            check(ui.main { current.state.value } == state)
            check(HomeTestGraph.calls.get() == 3)
            check(!HomeTestGraph.graph.isClosed)
        } finally {
            instrumentation.removeMonitor(monitor)
            ui.main { rotated?.finish() }
        }
    }
}
