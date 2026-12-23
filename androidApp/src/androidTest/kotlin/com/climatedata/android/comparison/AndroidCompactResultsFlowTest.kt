package com.climatedata.android.comparison

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle

class AndroidCompactResultsFlowTest(instrumentation: Instrumentation) {
    private val flow = AndroidComparisonFlowTest(instrumentation)
    fun datesValuesAndHeading() = flow.compactDatesValuesAndHeading()
    fun paginationWithChevrons() = flow.compactPaginationWithChevrons()
    fun crossYearAndLeapDay() = flow.compactCrossYearAndLeapDay()
}

object AndroidCompactResultsInstrumentation {
    fun run(instrumentation: Instrumentation) {
        val tests = AndroidCompactResultsFlowTest(instrumentation)
        val cases = listOf("datesValuesAndHeading" to { tests.datesValuesAndHeading() },
            "paginationWithChevrons" to { tests.paginationWithChevrons() },
            "crossYearAndLeapDay" to { tests.crossYearAndLeapDay() })
        for ((name, run) in cases) {
            try {
                run(); instrumentation.sendStatus(0, Bundle().apply { putString("compact_pass", name) })
            } catch (failure: Throwable) {
                instrumentation.finish(Activity.RESULT_CANCELED, Bundle().apply { putString("compact_failure", "$name: ${failure.stackTraceToString()}") })
                return
            }
        }
        instrumentation.finish(Activity.RESULT_OK, Bundle().apply { putInt("compact_tests", cases.size) })
    }
}
