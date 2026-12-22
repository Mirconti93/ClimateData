import contextlib
import io
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import domain
from verify import ROOT, VerificationError


def report_xml(test_class, *, count=None, classname=None, skip=False):
    minimum, expected = domain.ANDROID_FIXTURES[test_class]
    names = sorted(expected) + [f'extra{i}' for i in range(minimum - len(expected))]
    if count is not None:
        names = names[:count]
    return '<testsuite>' + ''.join(f'<testcase classname="{classname or "com.climatedata." + test_class}" name="{name}">{"<skipped/>" if skip else ""}</testcase>' for name in names) + '</testsuite>'


class AndroidDomainProofTests(unittest.TestCase):
    def test_all_expected_classes_and_cases_pass(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            path = directory / 'report.xml'
            for name, (minimum, _) in domain.ANDROID_FIXTURES.items():
                path.write_text(report_xml(name))
                self.assertEqual(minimum, domain.check_android_reports([path], name, directory, 0))

    def test_missing_empty_skipped_failed_wrong_class_and_missing_cases_fail(self):
        name = 'QueryValidationTest'
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            path = directory / 'report.xml'
            for xml in ('<testsuite/>', report_xml(name, skip=True), report_xml(name).replace('</testcase>', '<failure/></testcase>', 1), report_xml(name, classname='other.QueryValidationTest'), report_xml(name, classname='com.climatedata.NotQueryValidationTest'), report_xml(name, count=1), report_xml(name).replace('noSelectedLocationPreventsWeatherRequests', 'missingExpectedCase')):
                path.write_text(xml)
                with self.subTest(xml=xml[:100]), self.assertRaises(VerificationError):
                    domain.check_android_reports([path], name, directory, 0)
            with self.assertRaises(VerificationError):
                domain.check_android_reports([], name, directory, 0)

    def test_old_reports_and_reports_outside_current_output_fail(self):
        with tempfile.TemporaryDirectory() as temporary:
            directory = Path(temporary)
            path = directory / 'report.xml'
            path.write_text(report_xml('QueryValidationTest'))
            os.utime(path, ns=(1_000_000_000, 1_000_000_000))
            for root, started in ((directory, 2_000_000_000), (directory / 'new', 0)):
                with self.assertRaises(VerificationError):
                    domain.check_android_reports([path], 'QueryValidationTest', root, started)

    def test_wrappers_select_the_existing_common_test_classes(self):
        with patch('domain.targeted_android') as execute:
            domain.validation_android()
            domain.calendar_android()
            domain.weather_android()
            domain.geocoding_android()
            domain.archive_android()
            domain.policy_android()
            domain.comparison_android()
        self.assertEqual([('QueryValidationTest', 'validation'), ('ComparisonPlanTest', 'calendar'), ('WeatherSemanticsTest', 'weather'), ('GeocodingContractTest', 'geocoding'), ('ArchiveContractTest', 'archive'), ('RetrievalPolicyTest', 'policy'), ('ComparisonExecutionTest', 'comparison')], [call.args for call in execute.call_args_list])

    def test_build_uses_fresh_external_reports_android_profile_and_frozen_locks(self):
        outputs = []
        def execute(command, **kwargs):
            self.assertEqual(ROOT / 'shared', kwargs['cwd'])
            self.assertIn('-PverificationTargets=android', command)
            self.assertIn('--rerun-tasks', command)
            self.assertIn('testAndroidHostTest', command)
            self.assertNotIn('--write-locks', command)
            self.assertNotIn('jsBrowserTest', command)
            self.assertEqual(['--tests', 'com.climatedata.QueryValidationTest'], command[-2:])
            self.assertTrue(Path(command[command.index('-I') + 1]).is_file())
            output = Path(next(x.split('=', 1)[1] for x in command if x.startswith('-PverificationOutputRoot=')))
            self.assertFalse(output.is_relative_to(ROOT))
            self.assertNotIn(output, outputs)
            outputs.append(output)
            reports = output / 'shared/test-results/testAndroidHostTest'
            self.assertFalse(reports.exists())
            reports.mkdir(parents=True)
            (reports / 'report.xml').write_text(report_xml('QueryValidationTest'))
            return subprocess.CompletedProcess(command, 0, stdout='ANDROID_PROFILE shared targets=android', stderr='')
        with patch('domain.run_tests'), patch('domain.verification_environment', return_value={}), patch('domain.subprocess.run', side_effect=execute) as run, contextlib.redirect_stdout(io.StringIO()):
            domain.validation_android()
            domain.validation_android()
        self.assertEqual(2, run.call_count)

    def test_failed_build_missing_profile_or_missing_report_cannot_pass(self):
        for code, text in ((1, 'failure'), (0, ''), (0, 'ANDROID_PROFILE shared targets=android')):
            with patch('domain.run_tests'), patch('domain.verification_environment', return_value={}), patch('domain.subprocess.run', return_value=subprocess.CompletedProcess([], code, stdout=text, stderr='')), self.assertRaises(VerificationError):
                domain.validation_android()

    def test_missing_runner_tests_fail_before_build(self):
        with patch('domain.unittest.TestLoader.discover', return_value=unittest.TestSuite()), patch('domain.subprocess.run') as run, self.assertRaises(VerificationError):
            domain.validation_android()
        run.assert_not_called()
