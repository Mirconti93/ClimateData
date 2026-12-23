import subprocess
import unittest
from pathlib import Path
from unittest.mock import patch
from android_metric_state import android_metric_state, host_tests
from verify import ROOT, VerificationError


class MetricStateRunnerTests(unittest.TestCase):
    def test_gate_runs_targeted_state_and_existing_regressions(self):
        with patch('android_metric_state.run_tests'), patch('android_metric_state.verification_environment', return_value={}), patch('android_metric_state.host_tests') as run:
            android_metric_state()
        self.assertEqual(['android.presentation.AndroidMetricStateTest', 'android.presentation.AndroidComparisonFlowTest', 'android.presentation.AndroidQueryFlowTest'], [call.args[0] for call in run.call_args_list])

    def test_proof_is_standalone_android_frozen_and_uses_fresh_reports(self):
        result = subprocess.CompletedProcess([], 0, stdout='', stderr='')
        with patch('android_metric_state.subprocess.run', return_value=result) as run, patch('android_metric_state.check_baseline'), patch('android_metric_state.check_android_reports', return_value=8) as reports:
            host_tests('android.presentation.AndroidMetricStateTest', {})
        command = run.call_args.args[0]
        self.assertEqual(ROOT / 'androidApp', run.call_args.kwargs['cwd'])
        self.assertIn('-PverificationTargets=android', command)
        self.assertIn('--rerun-tasks', command)
        self.assertNotIn('--write-locks', command)
        self.assertEqual(['--tests', 'com.climatedata.android.presentation.AndroidMetricStateTest'], command[-2:])
        output = Path(next(arg.split('=', 1)[1] for arg in command if arg.startswith('-PverificationOutputRoot=')))
        self.assertFalse(output.is_relative_to(ROOT))
        self.assertEqual('android.presentation.AndroidMetricStateTest', reports.call_args.args[1])

    def test_build_failure_cannot_read_reports_or_continue(self):
        result = subprocess.CompletedProcess([], 1, stdout='failed', stderr='')
        with patch('android_metric_state.subprocess.run', return_value=result), patch('android_metric_state.check_android_reports') as reports:
            with self.assertRaises(VerificationError):
                host_tests('android.presentation.AndroidMetricStateTest', {})
        reports.assert_not_called()
        with patch('android_metric_state.run_tests'), patch('android_metric_state.verification_environment', return_value={}), patch('android_metric_state.host_tests', side_effect=VerificationError('failed')) as run:
            with self.assertRaises(VerificationError):
                android_metric_state()
            self.assertEqual(1, run.call_count)
