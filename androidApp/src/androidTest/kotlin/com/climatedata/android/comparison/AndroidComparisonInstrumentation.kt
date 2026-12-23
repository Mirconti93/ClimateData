package com.climatedata.android.comparison

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle

object AndroidComparisonInstrumentation {
    fun run(instrumentation: Instrumentation) {
        val tests = AndroidComparisonFlowTest(instrumentation)
        val cases = listOf("valuesPaginationAndAttributionsWithLargeText" to { tests.valuesPaginationAndAttributionsWithLargeText() },
            "partialRetryKeepsSubmittedQueryAndSuccessfulValues" to { tests.partialRetryKeepsSubmittedQueryAndSuccessfulValues() },
            "rotationPreservesViewModelGraphAndInFlightQuery" to { tests.rotationPreservesViewModelGraphAndInFlightQuery() },
            "oldResponseCannotReplaceNewComparison" to { tests.oldResponseCannotReplaceNewComparison() },
            "coverageLeapDayAndPendingPublicationRemainExplicit" to { tests.coverageLeapDayAndPendingPublicationRemainExplicit() })
        var passed = 0
        for ((name, run) in cases) {
            try {
                run(); passed++
                instrumentation.sendStatus(0, Bundle().apply { putString("comparison_pass", name) })
            } catch (failure: Throwable) {
                instrumentation.finish(Activity.RESULT_CANCELED, Bundle().apply { putString("comparison_failure", "$name: ${failure.stackTraceToString()}") })
                return
            }
        }
        instrumentation.finish(Activity.RESULT_OK, Bundle().apply { putInt("comparison_tests", passed) })
    }
}
