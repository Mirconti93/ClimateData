import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from web_smoke import ENGINES, check_report, integration_smoke_android_web, prepare_playwright
from verify import ROOT, VerificationError


def report(engines=ENGINES, status='passed'):
    return {'errors': [], 'suites': [{'suites': [{'specs': [{'tests': [
        {'projectName': engine, 'expectedStatus': 'passed', 'results': [{'status': status}]}
        for engine in engines]}]}]}]}


class WebSmokeTests(unittest.TestCase):
    def write_report(self, data):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        path = Path(temporary.name) / 'report.json'
        path.write_text(json.dumps(data))
        return path

    def test_all_three_real_executions_pass(self):
        self.assertEqual(3, check_report(self.write_report(report())))

    def test_missing_engine_zero_tests_and_failed_results_fail(self):
        for data in [report(set()), report({'chromium'}), report(status='failed'), report(status='skipped'), report(status='timedOut')]:
            with self.subTest(data=data), self.assertRaises(VerificationError):
                check_report(self.write_report(data))
        with self.assertRaises(VerificationError):
            check_report(Path('/no/such/playwright-report.json'))

    def test_expected_failures_and_unexecuted_tests_cannot_pass(self):
        data = report()
        test = data['suites'][0]['suites'][0]['specs'][0]['tests'][0]
        for change in ({'expectedStatus': 'failed'}, {'results': []}):
            original = dict(test)
            test.update(change)
            with self.assertRaises(VerificationError):
                check_report(self.write_report(data))
            test.clear(); test.update(original)
        data['errors'] = [{'message': 'runner failure'}]
        with self.assertRaises(VerificationError):
            check_report(self.write_report(data))

    def test_dependencies_are_staged_frozen_without_browser_download(self):
        with tempfile.TemporaryDirectory() as temporary, patch('web_smoke.subprocess.run') as run:
            stage = Path(temporary) / 'e2e'
            prepare_playwright(stage, {'PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD': '1'})
            self.assertEqual(2, run.call_count)
            self.assertEqual('ci', run.call_args_list[0].args[0][1])
            self.assertEqual(stage, run.call_args_list[0].kwargs['cwd'])
            self.assertNotIn('--prefix', run.call_args_list[0].args[0])
            self.assertNotIn('install', run.call_args_list[1].args[0])
            self.assertEqual('1.66.0', json.loads((stage / 'package.json').read_text())['devDependencies']['@playwright/test'])
        with self.assertRaises(VerificationError):
            prepare_playwright(ROOT / 'forbidden-output', {})

    def test_integration_requires_android_and_web_no_partial_success(self):
        with patch('android_koin.android_koin_mvi') as android, patch('web_smoke.web_smoke') as web:
            integration_smoke_android_web()
            android.assert_called_once(); web.assert_called_once()
        with patch('android_koin.android_koin_mvi', side_effect=VerificationError('missing API 36')), patch('web_smoke.web_smoke') as web:
            with self.assertRaises(VerificationError):
                integration_smoke_android_web()
            web.assert_not_called()
