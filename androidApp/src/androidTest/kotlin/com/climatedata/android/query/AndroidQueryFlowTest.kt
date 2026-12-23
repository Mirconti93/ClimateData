package com.climatedata.android.query

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.climatedata.android.MainActivity
import com.climatedata.android.presentation.*
import com.climatedata.domain.model.*
import com.climatedata.domain.repository.LocationRepository
import com.climatedata.domain.repository.WeatherRepository
import com.climatedata.domain.repository.WeatherWindow
import com.climatedata.domain.usecase.GetWeatherComparison
import com.climatedata.domain.usecase.SearchLocations
import com.climatedata.domain.usecase.ValidateComparisonQuery
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.*
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.koinApplication
import org.koin.dsl.module

/** Real Activity/Compose interactions through platform accessibility, with an isolated Koin fake graph. */
class AndroidQueryFlowTest(private val instrumentation: Instrumentation) {
    private val first = Location(1, "Legnano", 45.6, 8.9, "Europe/Rome", "Lombardia", "Italia")
    private val second = Location(2, "Legnano", -12.5, 130.0, "Australia/Darwin", null, "Australia")
    private lateinit var model: ClimateViewModel
    private val calls = mutableListOf<String>()
    private val ui = PlatformUi(instrumentation)
    private fun <T> main(block: () -> T) = ui.main(block)
    private fun allNodes() = ui.allNodes()
    private fun find(tag: String) = ui.find(tag)
    private fun click(tag: String) = ui.click(tag)
    private fun edit(tag: String, text: String) = ui.edit(tag, text)
    private fun await(condition: () -> Boolean) = ui.await(condition)
    private fun text(tag: String, expected: String) = ui.text(tag, expected)
    private fun withScreen(block: () -> Unit) {
        calls.clear()
        val clock = object : Clock { override fun now() = Instant.parse("2026-01-01T00:00:00Z") }
        val search = SearchLocations(object : LocationRepository {
            override suspend fun search(name: String): LocationSearchResult {
                calls += name
                return when (name) {
                    "empty" -> LocationSearchResult.Success(emptyList())
                    "offline" -> LocationSearchResult.Failure(LocationSearchError.NETWORK)
                    "badzone" -> LocationSearchResult.Success(listOf(first.copy(name = "Fuso non supportato", timeZoneId = "Not/AZone")))
                    "nozone" -> LocationSearchResult.Success(listOf(first.copy(name = "Fuso assente", timeZoneId = null)))
                    "slow" -> withContext(NonCancellable) { delay(1000); LocationSearchResult.Success(listOf(first.copy(name = "Vecchia"))) }
                    else -> LocationSearchResult.Success(listOf(first, second))
                }
            }
        })
        val comparison = GetWeatherComparison(object : WeatherRepository {
            override suspend fun load(location: Location, window: WeatherWindow): WeatherLoadResult =
                WeatherLoadResult.Unavailable(listOf(UnavailableWeatherWindow(window, CellStatus.OUT_OF_COVERAGE)))
        })
        val app = koinApplication { modules(module { viewModel { ClimateViewModel(search, ValidateComparisonQuery(clock), comparison) } }) }
        val store = ViewModelStore()
        val activity = instrumentation.startActivitySync(Intent(instrumentation.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)) as MainActivity
        try {
            val info = instrumentation.uiAutomation.serviceInfo
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            instrumentation.uiAutomation.serviceInfo = info
            main {
                model = app.koin.get()
                store.put("query", model)
                activity.setContent {
                    val state by model.state.collectAsStateWithLifecycle()
                    ClimateScreen(state, model::onIntent)
                }
            }
            find("query_search")
            block()
        } finally {
            main { store.clear(); activity.finish() }
            app.close()
        }
    }
    private fun select(name: String = "Legnano", index: Int = 0) {
        edit("query_search", name); click("query_search_submit")
        await { main { model.state.value.searchStatus == LocationSearchStatus.READY } }
        text("query_location_0", when (name) { "badzone" -> "Fuso non supportato"; "nozone" -> "Fuso assente"; else -> "Legnano" })
        instrumentation.uiAutomation.waitForIdle(100, 5000)
        click("query_location_$index")
        await { main { model.state.value.draft.location != null } }
    }
    private fun fill(start: String = "2025-08-01", end: String = "2025-08-30", years: String = "20") {
        // Validation fixtures may deliberately contain impossible dates, which the calendar cannot select.
        main { model.onIntent(ClimateIntent.SelectDateRange(start, end)) }
        edit("query_years", years)
    }
    private fun fieldError(tag: String, expected: String) { find("${tag}_error"); await { allNodes().any { it.text?.contains(expected) == true } } }

    private fun calendarSelectionAndCancellation() {
        click("query_date_range")
        fun day(number: String) {
            val locale = instrumentation.targetContext.resources.configuration.locales[0]
            val formatter = java.text.SimpleDateFormat(
                android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMMEEEEd"), locale)
            formatter.timeZone = java.util.TimeZone.getTimeZone("UTC")
            val date = formatter.format(java.util.Date(requireNotNull(calendarMillis("2025-08-${number.padStart(2, '0')}"))))
            // Material exposes the full localized date, possibly prefixed with range status.
            // Match month/year as well: the next visible month may contain the same day number.
            fun matches(node: AccessibilityNodeInfo) = node.isClickable && node.isVisibleToUser &&
                (node.text?.toString()?.endsWith(date) == true || node.contentDescription?.toString()?.endsWith(date) == true)
            await { allNodes().any(::matches) }
            check(allNodes().first(::matches).performAction(AccessibilityNodeInfo.ACTION_CLICK))
            ui.settle()
        }
        day("10"); day("15")
        // Calendar edits stay local until the whole range is confirmed.
        check(main { model.state.value.draft.startDate } == "2025-08-01")
        click("query_date_range_confirm")
        check(main { model.state.value.draft.startDate } == "2025-08-10")
        check(main { model.state.value.draft.endDate } == "2025-08-15")
        click("query_date_range"); day("20"); click("query_date_range_cancel")
        check(main { model.state.value.draft.startDate } == "2025-08-10")
        check(main { model.state.value.draft.endDate } == "2025-08-15")
    }

    fun searchSelectionAndValidation() = withScreen {
        edit("query_search", "Legnano"); click("query_search_submit")
        text("query_location_0", "Lombardia"); text("query_location_1", "Australia")
        click("query_location_1"); text("query_selected", "Selezionata: Legnano · Australia")
        fill(years = "2")
        calendarSelectionAndCancellation()
        fill(years = "2"); click("query_submit")
        text("query_validated", "2025-08-01")
        check(main { model.state.value.submittedQuery?.location } == second)
        check(main { model.state.value.errors.isEmpty() })
    }

    fun blankEmptyAndNetworkMessages() = withScreen {
        click("query_search_submit"); text("query_search_message", "Inserisci il nome")
        check(main { calls.isEmpty() })
        edit("query_search", "empty"); click("query_search_submit"); text("query_search_message", "Nessuna località trovata")
        edit("query_search", "offline"); click("query_search_submit"); text("query_search_message", "Controlla la connessione")
        check(main { calls.toList() } == listOf("empty", "offline"))
    }

    fun invalidFieldsAndTimeZoneMessages() = withScreen {
        click("query_submit"); text("query_location_error", "Seleziona una località")
        select()
        fill(start = "2025-02-30"); click("query_submit"); fieldError("query_start", "Data non valida")
        fill(start = "2025-08-30", end = "2025-08-01"); click("query_submit"); fieldError("query_end", "precede quella iniziale")
        fill(end = "2026-01-02"); click("query_submit"); fieldError("query_end", "futura nella località")
        fill(years = "1.5"); click("query_submit"); fieldError("query_years", "numero intero positivo")
        select("badzone"); fill(); click("query_submit"); text("query_location_error", "non supportato")
        select("nozone"); fill(); click("query_submit"); text("query_location_error", "assente")
        check(main { model.state.value.submittedQuery } == null)
    }

    fun obsoleteSearchDoesNotReplaceResults() = withScreen {
        edit("query_search", "slow"); click("query_search_submit")
        await { main { "slow" in calls } }
        edit("query_search", "Legnano"); click("query_search_submit")
        text("query_location_1", "Australia")
        SystemClock.sleep(1200)
        text("query_location_1", "Australia")
        check(main { model.state.value.locations } == listOf(first, second))
    }
}
