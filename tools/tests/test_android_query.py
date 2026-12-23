import unittest
from unittest.mock import patch
from android_query import CASES, RUNNER, android_query
from bootstrap import check_instrumentation
from verify import ROOT, VerificationError


class AndroidQueryRunnerTests(unittest.TestCase):
    def test_ui_proof_requires_all_cases_and_both_completion_markers(self):
        text = '\n'.join(f'INSTRUMENTATION_STATUS: query_pass={case}' for case in sorted(CASES)) + '\nINSTRUMENTATION_RESULT: query_tests=4\nINSTRUMENTATION_CODE: -1'
        check_instrumentation(text, CASES, 'query')
        for bad in ('', text.replace('query_tests=4', 'query_tests=0'), text.replace('CODE: -1', 'CODE: 0'), text.replace('query_pass=searchSelectionAndValidation', 'query_pass=skipped'), text + '\nquery_failure=broken'):
            with self.assertRaises(VerificationError):
                check_instrumentation(bad, CASES, 'query')

    def test_query_gate_reuses_instrumented_runner_with_targeted_host_class(self):
        with patch('android_query.instrumented_android') as execute:
            android_query()
        execute.assert_called_once_with(test_pattern='test_android_query.py', shared_class=None, host_class='android.presentation.AndroidQueryFlowTest', runner=RUNNER, cases=CASES, prefix='query', instrumentation_args=('-e', 'suite', 'query'))

    def test_platform_driver_keeps_polling_bounded_and_matches_full_calendar_dates(self):
        base = ROOT / 'androidApp/src/androidTest/kotlin/com/climatedata/android/query'
        driver = (base / 'PlatformUi.kt').read_text()
        self.assertNotIn('waitForIdleSync()', driver)
        self.assertIn('waitForIdle(50, 250)', driver)
        self.assertIn('catch (_: TimeoutException)', driver)
        polling = driver.split('fun await(condition: () -> Boolean)', 1)[1].split('fun text(', 1)[0]
        self.assertIn('15_000', polling)
        self.assertNotIn('settle()', polling)
        calendar = (base / 'AndroidQueryFlowTest.kt').read_text()
        self.assertIn('getBestDateTimePattern(locale, "yMMMMEEEEd")', calendar)
        self.assertIn('endsWith(date)', calendar)
        for expected in ('== "2025-08-10"', '== "2025-08-15"'):
            self.assertIn(expected, calendar)

    def test_viewmodel_and_reducer_keep_business_and_di_outside_presentation(self):
        base = ROOT / 'androidApp/src/main/kotlin/com/climatedata/android/presentation'
        vm = (base / 'ClimateViewModel.kt').read_text()
        for forbidden in ('org.koin', 'domain.repository', 'io.ktor', 'LocalDate.parse', 'TimeZone.of'):
            self.assertNotIn(forbidden, vm)
        for required in ('private val searchLocations: SearchLocations', 'private val validateQuery: ValidateComparisonQuery', 'viewModelScope.launch', 'ensureActive()', 'asStateFlow()'):
            self.assertIn(required, vm)
        reducer = (base / 'ClimateMvi.kt').read_text()
        self.assertIn('message.id != state.searchId', reducer)
        self.assertNotIn('kotlinx.coroutines', reducer)
        self.assertNotIn('org.koin', reducer)
        self.assertIn('ClimateViewModel(get(), get(), get())', (ROOT / 'androidApp/src/main/kotlin/com/climatedata/android/di/AndroidModule.kt').read_text())
