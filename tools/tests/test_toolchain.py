import subprocess
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from toolchain import android_web, require_artifact, verification_environment
from verify import ROOT, VerificationError


class ToolchainTests(unittest.TestCase):
    def test_partial_proof_runs_three_standalone_builds_frozen(self):
        with patch("toolchain.verification_environment", return_value={}), patch("toolchain.subprocess.run") as run, patch("toolchain.check_junit", return_value=1) as reports, patch("toolchain.require_artifact"):
            android_web()
        self.assertEqual(3, run.call_count)
        self.assertEqual(3, reports.call_count)
        for call, module in zip(run.call_args_list, ("shared", "androidApp", "webApp")):
            command = call.args[0]
            self.assertEqual(ROOT / module, call.kwargs["cwd"])
            self.assertIn("--rerun-tasks", command)
            self.assertIn("verifyToolchain", command)
            self.assertIn("-PverificationTargets=android-web", command)
            self.assertNotIn("--write-locks", command)
            self.assertTrue(call.kwargs["check"])
        self.assertIn("testAndroidHostTest", run.call_args_list[0].args[0])

    def test_build_failure_stops_partial_proof(self):
        with patch("toolchain.verification_environment", return_value={}), patch("toolchain.subprocess.run", side_effect=subprocess.CalledProcessError(1, "gradle")) as run:
            with self.assertRaises(subprocess.CalledProcessError):
                android_web()
        self.assertEqual(1, run.call_count)

    def test_jdk17_is_required_without_silent_fallback(self):
        with patch("toolchain.sys.platform", "linux"), patch("toolchain.subprocess.run", return_value=subprocess.CompletedProcess([], 0, stdout="openjdk 25.0.1\n")):
            with self.assertRaises(VerificationError):
                verification_environment()

    def test_macos_selects_existing_jdk17_without_global_changes(self):
        responses = [subprocess.CompletedProcess([], 0, stdout=value) for value in ("openjdk 25.0.1\n", "/local/jdk17\n", "openjdk 17.0.18\n")]
        with patch("toolchain.sys.platform", "darwin"), patch("toolchain.subprocess.run", side_effect=responses) as run:
            env = verification_environment()
        self.assertEqual("/local/jdk17", env["JAVA_HOME"])
        self.assertEqual(["/usr/libexec/java_home", "-v", "17"], run.call_args_list[1].args[0])

    def test_gradle_checks_resolved_plugins_and_runtime(self):
        policy = (ROOT / "gradle/module-conventions.gradle.kts").read_text()
        for assertion in ('gradle.gradleVersion == "9.5.1"', 'JavaVersion.current() == JavaVersion.VERSION_17', 'kotlinOrigin.contains("2.4.21")', 'agp == "9.1.0"'):
            self.assertIn(assertion, policy)

    def test_wrong_host_report_location_fails(self):
        with patch("toolchain.verification_environment", return_value={}), patch("toolchain.subprocess.run"):
            with self.assertRaises(VerificationError):
                android_web()

    def test_missing_and_empty_artifact_fail(self):
        with tempfile.TemporaryDirectory() as temporary:
            file = Path(temporary) / "artifact.apk"
            for files in ([], [file]):
                with self.assertRaises(VerificationError):
                    require_artifact(files, "APK")
            file.touch()
            with self.assertRaises(VerificationError):
                require_artifact([file], "APK")
            file.write_bytes(b"artifact")
            require_artifact([file], "APK")
