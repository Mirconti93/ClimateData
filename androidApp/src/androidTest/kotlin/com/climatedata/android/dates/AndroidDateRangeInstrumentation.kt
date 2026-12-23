package com.climatedata.android.dates

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle

object AndroidDateRangeInstrumentation {
    fun run(instrumentation: Instrumentation) {
        val tests = AndroidDateRangeFlowTest(instrumentation)
        val cases = listOf(
            "confirmCancelBackAndReopen" to { tests.confirmCancelBackAndReopen() },
            "singleDayLeapDayAndCrossYear" to { tests.singleDayLeapDayAndCrossYear() },
            "emptyDraftRotationAndLargeText" to { tests.emptyDraftRotationAndLargeText() },
            "extremeYearsAreSelectable" to { tests.extremeYearsAreSelectable() })
        for ((name, run) in cases) {
            try {
                run()
                instrumentation.sendStatus(0, Bundle().apply { putString("dates_pass", name) })
            } catch (failure: Throwable) {
                instrumentation.finish(Activity.RESULT_CANCELED, Bundle().apply { putString("dates_failure", "$name: ${failure.stackTraceToString()}") })
                return
            }
        }
        instrumentation.finish(Activity.RESULT_OK, Bundle().apply { putInt("dates_tests", cases.size) })
    }
}
