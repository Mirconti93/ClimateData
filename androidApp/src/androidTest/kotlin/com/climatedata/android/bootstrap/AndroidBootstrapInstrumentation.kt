package com.climatedata.android.bootstrap

import android.app.Activity
import android.app.Application
import android.app.Instrumentation
import android.os.Bundle

/** Minimal platform Instrumentation entry point: no extra test framework/runtime dependency. */
class AndroidBootstrapInstrumentation : Instrumentation() {
    private var compactSuite = false
    private var homeSuite = false
    private var dateRangeSuite = false
    private var querySuite = false
    private var comparisonSuite = false
    override fun onCreate(arguments: Bundle?) {
        super.onCreate(arguments)
        compactSuite = arguments?.getString("suite") == "compact"
        homeSuite = arguments?.getString("suite") == "home"
        dateRangeSuite = arguments?.getString("suite") == "dates"
        querySuite = arguments?.getString("suite") == "query"
        comparisonSuite = arguments?.getString("suite") == "comparison"
        start()
    }
    override fun callApplicationOnCreate(app: Application) {
        if (homeSuite || comparisonSuite || compactSuite) com.climatedata.android.home.HomeTestGraph.start(app)
        else super.callApplicationOnCreate(app)
    }
    override fun onStart() {
        if (compactSuite) {
            try { com.climatedata.android.comparison.AndroidCompactResultsInstrumentation.run(this) }
            finally { com.climatedata.android.home.HomeTestGraph.close() }
            return
        }
        if (homeSuite) {
            try { com.climatedata.android.home.AndroidHomeInstrumentation.run(this) }
            finally { com.climatedata.android.home.HomeTestGraph.close() }
            return
        }
        if (dateRangeSuite) {
            com.climatedata.android.dates.AndroidDateRangeInstrumentation.run(this)
            return
        }
        if (comparisonSuite) {
            try { com.climatedata.android.comparison.AndroidComparisonInstrumentation.run(this) }
            finally { com.climatedata.android.home.HomeTestGraph.close() }
            return
        }
        if (querySuite) {
            com.climatedata.android.query.AndroidQueryInstrumentation.run(this)
            return
        }
        val tests = AndroidBootstrapTest(this)
        val cases = listOf("realOkHttpFactory" to { tests.realOkHttpFactory() },
            "isolatedGraphs" to { tests.isolatedGraphs() },
            "viewModelCancellation" to { tests.viewModelCancellation() })
        var passed = 0
        for ((name, run) in cases) {
            try {
                run(); passed++
                sendStatus(0, Bundle().apply { putString("bootstrap_pass", name) })
            } catch (failure: Throwable) {
                finish(Activity.RESULT_CANCELED, Bundle().apply { putString("bootstrap_failure", "$name: ${failure.stackTraceToString()}") })
                return
            }
        }
        finish(Activity.RESULT_OK, Bundle().apply { putInt("bootstrap_tests", passed) })
    }
}
