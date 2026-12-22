package com.climatedata.android.query

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle

object AndroidQueryInstrumentation {
    fun run(instrumentation: Instrumentation) {
        val tests = AndroidQueryFlowTest(instrumentation)
        val cases = listOf("searchSelectionAndValidation" to { tests.searchSelectionAndValidation() },
            "blankEmptyAndNetworkMessages" to { tests.blankEmptyAndNetworkMessages() },
            "invalidFieldsAndTimeZoneMessages" to { tests.invalidFieldsAndTimeZoneMessages() },
            "obsoleteSearchDoesNotReplaceResults" to { tests.obsoleteSearchDoesNotReplaceResults() })
        var passed = 0
        for ((name, run) in cases) {
            try {
                run(); passed++
                instrumentation.sendStatus(0, Bundle().apply { putString("query_pass", name) })
            } catch (failure: Throwable) {
                instrumentation.finish(Activity.RESULT_CANCELED, Bundle().apply { putString("query_failure", "$name: ${failure.stackTraceToString()}") })
                return
            }
        }
        instrumentation.finish(Activity.RESULT_OK, Bundle().apply { putInt("query_tests", passed) })
    }
}
