import unittest
from unittest.mock import patch
from android_comparison import CASES, RUNNER, android_comparison
from bootstrap import check_instrumentation
from verify import ROOT, VerificationError


class AndroidComparisonRunnerTests(unittest.TestCase):
    def test_all_ui_scenarios_and_final_result_are_mandatory(self):
        text = '\n'.join(f'INSTRUMENTATION_STATUS: comparison_pass={name}' for name in sorted(CASES)) + '\nINSTRUMENTATION_RESULT: comparison_tests=5\nINSTRUMENTATION_CODE: -1'
        check_instrumentation(text, CASES, 'comparison')
        for bad in ('', text.replace('comparison_tests=5', 'comparison_tests=0'), text.replace('CODE: -1', 'CODE: 0'), text.replace('comparison_pass=oldResponseCannotReplaceNewComparison', 'comparison_pass=skipped'), text + '\ncomparison_failure=failed', text + '\nINSTRUMENTATION_CODE: 0'):
            with self.assertRaises(VerificationError):
                check_instrumentation(bad, CASES, 'comparison')

    def test_comparison_reuses_existing_instrumented_runner(self):
        with patch('android_comparison.instrumented_android') as execute:
            android_comparison()
        execute.assert_called_once_with(test_pattern='test_android_comparison.py', shared_class=None, host_class='android.presentation.AndroidComparisonFlowTest', runner=RUNNER, cases=CASES, prefix='comparison', instrumentation_args=('-e', 'suite', 'comparison'))

    def test_request_identity_and_accessible_sources_are_present(self):
        base = ROOT / 'androidApp/src/main/kotlin/com/climatedata/android/presentation'
        vm = (base / 'ClimateViewModel.kt').read_text()
        self.assertIn('private val comparison: GetWeatherComparison', vm)
        self.assertIn('comparison.retry(previous, update)', vm)
        self.assertNotIn('domain.repository', vm)
        reducer = (base / 'ClimateMvi.kt').read_text()
        self.assertIn('message.id != state.comparisonId', reducer)
        self.assertIn('message.snapshot.query != state.submittedQuery', reducer)
        ui = (base / 'ComparisonResults.kt').read_text()
        for required in ('LiveRegionMode.Polite', 'mergeDescendants = true', 'Temperatura minima', 'Temperatura media', 'Temperatura massima', 'CC BY 4.0', 'GeoNames', 'rianalisi', 'ScrollableTabRow', 'state.metricCatalog.forEachIndexed', 'ClimateIntent.SelectMetric'):
            self.assertIn(required, ui)
        flow = (ROOT / 'androidApp/src/androidTest/kotlin/com/climatedata/android/comparison/AndroidComparisonFlowTest.kt').read_text()
        self.assertNotIn('activity.setContent', flow)
        self.assertIn('HomeTestGraph.weatherAnswer', flow)
        self.assertIn('daily_extra', flow)
        self.assertIn('Unselected metric visible', flow)
