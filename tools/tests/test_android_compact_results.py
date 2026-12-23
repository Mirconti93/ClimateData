import unittest
from unittest.mock import patch
from android_compact_results import android_compact_results, CASES, RUNNER
from bootstrap import check_instrumentation
from verify import ROOT, VerificationError


class CompactRunnerTests(unittest.TestCase):
    def test_gate_requires_all_cases_and_both_completion_markers(self):
        text = '\n'.join(f'INSTRUMENTATION_STATUS: compact_pass={case}' for case in sorted(CASES)) + '\nINSTRUMENTATION_RESULT: compact_tests=3\nINSTRUMENTATION_CODE: -1'
        check_instrumentation(text, CASES, 'compact')
        for bad in ('', text.replace('compact_tests=3', 'compact_tests=0'), text.replace('CODE: -1', 'CODE: 0'), text + '\ncompact_failure=broken'):
            with self.assertRaises(VerificationError):
                check_instrumentation(bad, CASES, 'compact')

    def test_uses_existing_runner_with_explicit_host_and_ui_scope(self):
        with patch('android_compact_results.instrumented_android') as run:
            android_compact_results()
        run.assert_called_once_with(test_pattern='test_android_compact_results.py', shared_class=None,
                                    host_class='android.presentation.AndroidCompactResultsTest', runner=RUNNER,
                                    cases=CASES, prefix='compact', instrumentation_args=('-e', 'suite', 'compact'), instrumentation_timeout=600)

    def test_renderer_uses_single_page_constant_and_accessible_chevrons(self):
        source = (ROOT / 'androidApp/src/main/kotlin/com/climatedata/android/presentation/ComparisonResults.kt').read_text()
        self.assertIn('SERIES_PAGE_SIZE = 20', source)
        self.assertIn('comparison_metric_heading', source)
        self.assertIn('heading()', source)
        self.assertIn('contentDescription = row.accessible', source)
        self.assertIn('Pagina precedente', source)
        self.assertIn('Pagina successiva', source)
        self.assertNotIn('Text("Anni prima")', source)
        self.assertNotIn('Text("Anni dopo")', source)
