import contextlib
import io
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import verify


class RunnerTests(unittest.TestCase):
    def run_case(self, case):
        return verify.run_tests(unittest.TestSuite([case]), io.StringIO())

    def test_zero_tests_fail(self):
        with self.assertRaises(verify.VerificationError):
            verify.run_tests(unittest.TestSuite(), io.StringIO())

    def test_skipped_only_tests_fail(self):
        class Skipped(unittest.TestCase):
            @unittest.skip("deliberate negative fixture")
            def runTest(self):
                pass
        with self.assertRaises(verify.VerificationError):
            self.run_case(Skipped())

    def test_failing_tests_fail(self):
        class Failed(unittest.TestCase):
            def runTest(self):
                self.fail("deliberate negative fixture")
        with self.assertRaises(verify.VerificationError):
            self.run_case(Failed())

    def test_legitimate_passing_test(self):
        class Passed(unittest.TestCase):
            def runTest(self):
                self.assertEqual(4, 2 + 2)
        self.assertEqual(1, self.run_case(Passed()))

    def test_unknown_and_unimplemented_suites_fail(self):
        for args in ([], ["unknown"], ["integration-smoke"], ["architecture", "extra"]):
            with self.subTest(args=args), contextlib.redirect_stderr(io.StringIO()), contextlib.redirect_stdout(io.StringIO()) as stdout:
                self.assertEqual(2, verify.main(args))
                self.assertNotIn("PASS", stdout.getvalue())

    def test_main_prints_pass_only_after_success(self):
        def fail():
            raise verify.VerificationError("negative fixture")
        for fn, expected in ((fail, 1), (lambda: None, 0)):
            with patch.dict(verify.SUITES, {"fixture": fn}, clear=True), contextlib.redirect_stdout(io.StringIO()) as stdout, contextlib.redirect_stderr(io.StringIO()):
                self.assertEqual(expected, verify.main(["fixture"]))
                self.assertEqual("PASS fixture\n" if expected == 0 else "", stdout.getvalue())

    def test_build_paths_are_external_and_tests_rerun(self):
        with tempfile.TemporaryDirectory() as tmp:
            command = verify.gradle_command(Path(tmp), ":shared:testDebugUnitTest")
            self.assertIn("--rerun-tasks", command)
            self.assertIn(str(Path(tmp).resolve() / "cache"), command)
        with self.assertRaises(verify.VerificationError):
            verify.gradle_command(verify.ROOT / "build", "help")

    def test_junit_reports_cannot_pass_vacuously(self):
        with tempfile.TemporaryDirectory() as tmp:
            report = Path(tmp) / "report.xml"
            for xml in ('<testsuite/>', '<testsuite><testcase><skipped/></testcase></testsuite>', '<testsuite><testcase><failure/></testcase></testsuite>', '<testsuite><testcase><error/></testcase></testsuite>'):
                report.write_text(xml)
                with self.subTest(xml=xml), self.assertRaises(verify.VerificationError):
                    verify.check_junit([report])
            report.write_text('<testsuite><testcase name="executed"/></testsuite>')
            self.assertEqual(1, verify.check_junit([report]))
        with self.assertRaises(verify.VerificationError):
            verify.check_junit([])

    def test_junit_rejects_entity_definitions(self):
        with tempfile.TemporaryDirectory() as tmp:
            report = Path(tmp) / "report.xml"
            report.write_text('<!DOCTYPE x [<!ENTITY x "boom">]><testsuite><testcase name="&x;"/></testsuite>')
            with self.assertRaises(verify.VerificationError):
                verify.check_junit([report])
