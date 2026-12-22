from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from bootstrap import CASES, check_instrumentation, single_apk, bootstrap_android
from verify import VerificationError


def report():
    return '\n'.join(f'INSTRUMENTATION_STATUS: bootstrap_pass={name}' for name in sorted(CASES)) + '\nINSTRUMENTATION_RESULT: bootstrap_tests=3\nINSTRUMENTATION_CODE: -1\n'


class BootstrapRunnerTests(unittest.TestCase):
    def test_instrumentation_requires_every_named_case_and_final_success(self):
        check_instrumentation(report())
        for text in ('', 'INSTRUMENTATION_CODE: -1', report().replace('bootstrap_tests=3', 'bootstrap_tests=0'), report().replace('CODE: -1', 'CODE: 0'), report().replace('bootstrap_pass=realOkHttpFactory', 'bootstrap_pass=skipped'), report() + '\nINSTRUMENTATION_STATUS: bootstrap_pass=realOkHttpFactory', report() + '\nbootstrap_failure=negative fixture', report() + '\nINSTRUMENTATION_CODE: 0', report() + '\nINSTRUMENTATION_RESULT: bootstrap_tests=0'):
            with self.subTest(text=text), self.assertRaises(VerificationError):
                check_instrumentation(text)

    def test_apks_cannot_be_missing_empty_or_ambiguous(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            with self.assertRaises(VerificationError):
                single_apk(root)
            first = root / 'app.apk'
            first.touch()
            with self.assertRaises(VerificationError):
                single_apk(root)
            first.write_bytes(b'APK')
            self.assertEqual(first, single_apk(root))
            (root / 'other.apk').write_bytes(b'APK')
            with self.assertRaises(VerificationError):
                single_apk(root)

    def test_missing_runtime_stops_before_gradle_or_shared_tests(self):
        with patch('bootstrap.run_tests'), patch('bootstrap.verification_environment', return_value={}), patch('bootstrap.required_devices', side_effect=VerificationError('missing runtime')), patch('bootstrap.targeted_android') as shared, self.assertRaises(VerificationError):
            bootstrap_android()
        shared.assert_not_called()

    def test_missing_runner_tests_fail(self):
        with patch('bootstrap.unittest.TestLoader.discover', return_value=unittest.TestSuite()), self.assertRaises(VerificationError):
            bootstrap_android()
