import tempfile
import time
import unittest
from pathlib import Path
from unittest.mock import patch

from domain import ANDROID_FIXTURES, check_android_reports, metrics_android, data_metrics_android
from verify import VerificationError, SUITES


class MetricRunnerTests(unittest.TestCase):
    def test_metrics_gate_runs_model_and_existing_semantics_on_android_only(self):
        with patch('domain.run_tests'), patch('domain.targeted_android') as run:
            metrics_android()
        self.assertEqual([('DailyMetricModelTest', 'metrics'), ('WeatherSemanticsTest', 'metrics-regression')],
                         [call.args for call in run.call_args_list])
        self.assertIn('domain-metrics-android', SUITES)

    def test_data_metrics_gate_targets_archive_snapshot_and_existing_regressions(self):
        with patch('domain.run_tests'), patch('domain.targeted_android') as run:
            data_metrics_android()
        self.assertEqual(['DailyMetricArchiveTest', 'DailyMetricSnapshotTest', 'ArchiveContractTest', 'ComparisonExecutionTest'],
                         [call.args[0] for call in run.call_args_list])
        self.assertIn('data-metrics-android', SUITES)
        with patch('domain.run_tests'), patch('domain.targeted_android', side_effect=VerificationError('failed')) as run:
            with self.assertRaises(VerificationError):
                data_metrics_android()
            self.assertEqual(1, run.call_count)

    def test_model_failure_stops_before_regression(self):
        with patch('domain.run_tests'), patch('domain.targeted_android', side_effect=VerificationError('failed')) as run:
            with self.assertRaises(VerificationError):
                metrics_android()
        self.assertEqual(1, run.call_count)

    def test_model_reports_require_all_named_cases_and_reject_wrong_skipped_or_stale_reports(self):
        names = sorted(ANDROID_FIXTURES['DailyMetricModelTest'][1])
        def report(cases, cls='DailyMetricModelTest', skipped=False):
            return '<testsuite>' + ''.join(
                f'<testcase classname="com.climatedata.{cls}" name="{name}">' +
                ('<skipped/>' if skipped else '') + '</testcase>' for name in cases) + '</testsuite>'
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            path = root / 'TEST-model.xml'
            started = time.time_ns()
            path.write_text(report(names))
            self.assertEqual(7, check_android_reports([path], 'DailyMetricModelTest', root, started))
            for xml in (report(names[:-1]), report(names[:-1] + [names[0]]), report(names, 'WeatherSemanticsTest'), report(names, skipped=True)):
                path.write_text(xml)
                with self.assertRaises(VerificationError):
                    check_android_reports([path], 'DailyMetricModelTest', root, started)
            path.write_text(report(names))
            with self.assertRaises(VerificationError):
                check_android_reports([path], 'DailyMetricModelTest', root, time.time_ns() + 1_000_000_000)
            with self.assertRaises(VerificationError):
                check_android_reports([], 'DailyMetricModelTest', root, started)
