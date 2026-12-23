package com.climatedata.android.home

import android.app.Activity
import android.app.Instrumentation
import android.os.Bundle

object AndroidHomeInstrumentation {
    fun run(instrumentation: Instrumentation) {
        val tests = AndroidHomeFlowTest(instrumentation)
        val cases = listOf(
            "initialHomeValidationAndSystemBack" to { tests.initialHomeValidationAndSystemBack() },
            "informationReturnPreservesDraftAndResults" to { tests.informationReturnPreservesDraftAndResults() },
            "rotationPreservesInformationRouteAndQuery" to { tests.rotationPreservesInformationRouteAndQuery() })
        for ((name, run) in cases) {
            try {
                run()
                instrumentation.sendStatus(0, Bundle().apply { putString("home_pass", name) })
            } catch (failure: Throwable) {
                instrumentation.finish(Activity.RESULT_CANCELED, Bundle().apply { putString("home_failure", "$name: ${failure.stackTraceToString()}") })
                return
            }
        }
        instrumentation.finish(Activity.RESULT_OK, Bundle().apply { putInt("home_tests", cases.size) })
    }
}
