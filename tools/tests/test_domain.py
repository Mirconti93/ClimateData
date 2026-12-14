from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

from domain import calendar_android_web, check_targeted_reports, validation_android_web, weather_android_web
from verify import ROOT, VerificationError


class DomainProofTests(unittest.TestCase):
    def report(self, xml):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        path = Path(temporary.name) / "test.xml"
        path.write_text(xml)
        return [path]

    def test_targeted_report_passes(self):
        self.assertEqual(1, check_targeted_reports(self.report('<testsuite><testcase classname="com.climatedata.QueryValidationTest" name="valid"/></testsuite>'), "QueryValidationTest"))

    def test_missing_zero_skipped_failed_and_wrong_class_fail(self):
        xmls = ['<testsuite/>', '<testsuite><testcase classname="QueryValidationTest"><skipped/></testcase></testsuite>', '<testsuite><testcase classname="QueryValidationTest"><failure/></testcase></testsuite>', '<testsuite><testcase classname="AppInfoTest"/></testsuite>', '<testsuite><testcase/></testsuite>', '<testsuite><testcase classname="QueryValidationTest"/><testcase classname="QueryValidationTest"><skipped/></testcase></testsuite>']
        with self.assertRaises(VerificationError):
            check_targeted_reports([], "QueryValidationTest")
        for xml in xmls:
            with self.subTest(xml=xml), self.assertRaises(VerificationError):
                check_targeted_reports(self.report(xml), "QueryValidationTest")

    def test_builds_are_targeted_standalone_partial_and_frozen(self):
        with patch("domain.verification_environment", return_value={}), patch("domain.subprocess.run") as run, patch("domain.check_targeted_reports", return_value=17) as reports:
            validation_android_web()
        self.assertEqual(2, run.call_count)
        self.assertEqual(2, reports.call_count)
        for call, task in zip(run.call_args_list, ("testAndroidHostTest", "jsBrowserTest")):
            command = call.args[0]
            self.assertEqual(ROOT / "shared", call.kwargs["cwd"])
            self.assertIn(task, command)
            self.assertIn("--rerun-tasks", command)
            self.assertIn("-PverificationTargets=android-web", command)
            self.assertEqual(["--tests", "com.climatedata.QueryValidationTest"], command[-2:])
            self.assertNotIn("--write-locks", command)
            self.assertTrue(call.kwargs["check"])
            output = next(arg.split("=", 1)[1] for arg in command if arg.startswith("-PverificationOutputRoot="))
            self.assertFalse(Path(output).is_relative_to(ROOT))

    def test_calendar_proof_runs_only_comparison_plan_tests_on_both_runtimes(self):
        with patch("domain.verification_environment", return_value={}), patch("domain.subprocess.run") as run, patch("domain.check_targeted_reports", return_value=14) as reports:
            calendar_android_web()
        self.assertEqual(2, run.call_count)
        self.assertEqual(2, reports.call_count)
        for call in run.call_args_list:
            self.assertEqual(["--tests", "com.climatedata.ComparisonPlanTest"], call.args[0][-2:])
            self.assertEqual(ROOT / "shared", call.kwargs["cwd"])
            self.assertIn("-PverificationTargets=android-web", call.args[0])
            self.assertNotIn("--write-locks", call.args[0])
        for call in reports.call_args_list:
            self.assertEqual("ComparisonPlanTest", call.args[1])

    def test_calendar_proof_cannot_pass_on_validation_reports(self):
        with self.assertRaises(VerificationError):
            check_targeted_reports(self.report('<testsuite><testcase classname="com.climatedata.QueryValidationTest"/></testsuite>'), "ComparisonPlanTest")

    def test_weather_proof_is_targeted_and_frozen_on_both_runtimes(self):
        with patch("domain.verification_environment", return_value={}), patch("domain.subprocess.run") as run, patch("domain.check_targeted_reports", return_value=13) as reports:
            weather_android_web()
        self.assertEqual(2, run.call_count)
        self.assertEqual(2, reports.call_count)
        for call in run.call_args_list:
            self.assertEqual(["--tests", "com.climatedata.WeatherSemanticsTest"], call.args[0][-2:])
            self.assertEqual(ROOT / "shared", call.kwargs["cwd"])
            self.assertIn("--rerun-tasks", call.args[0])
            self.assertIn("-PverificationTargets=android-web", call.args[0])
            self.assertNotIn("--write-locks", call.args[0])
        for call in reports.call_args_list:
            self.assertEqual("WeatherSemanticsTest", call.args[1])

    def test_weather_proof_rejects_other_passing_domain_reports(self):
        with self.assertRaises(VerificationError):
            check_targeted_reports(self.report('<testsuite><testcase classname="ComparisonPlanTest"/></testsuite>'), "WeatherSemanticsTest")

    def test_build_failure_never_reads_reports_or_continues(self):
        with patch("domain.verification_environment", return_value={}), patch("domain.subprocess.run", side_effect=subprocess.CalledProcessError(1, "gradle")) as run, patch("domain.check_targeted_reports") as reports:
            with self.assertRaises(subprocess.CalledProcessError):
                validation_android_web()
        self.assertEqual(1, run.call_count)
        reports.assert_not_called()

    def test_missing_report_stops_before_js(self):
        with patch("domain.verification_environment", return_value={}), patch("domain.subprocess.run") as run:
            with self.assertRaises(VerificationError):
                validation_android_web()
        self.assertEqual(1, run.call_count)
