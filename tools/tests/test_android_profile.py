import contextlib
import io
from pathlib import Path
import subprocess
import unittest
from unittest.mock import patch

from android_profile import configuration_android, check_profile_output, PROFILE_ASSERTIONS
from verify import ROOT, VerificationError
import verify


class AndroidProfileTests(unittest.TestCase):
    def test_profiles_keep_historical_targets_and_guard_optional_source_sets(self):
        shared = (ROOT / 'shared/build.gradle.kts').read_text()
        self.assertIn('setOf("all", "android-web", "android")', shared)
        self.assertIn('if (verificationTargets == "all") {\n        iosArm64', shared)
        self.assertIn('if (verificationTargets != "android") {\n        js {', shared)
        self.assertIn('findByName("jsMain")?.dependencies', shared)
        self.assertIn('findByName("iosMain")?.dependencies', shared)
        self.assertIn('plugins.withType<org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin>', shared)
        settings = (ROOT / 'settings.gradle.kts').read_text()
        self.assertIn('if (verificationTargets != "android") {\n    includeBuild("webApp")', settings)
        build = (ROOT / 'build.gradle.kts').read_text()
        for task in ('jsBrowserDistribution', 'jsBrowserTest'):
            self.assertIn(f'if (!androidOnly) dependsOn(gradle.includedBuild("webApp").task(":{task}"))', build)
        self.assertEqual(2, build.count('activeBuilds.forEach'))

    def test_configuration_probes_every_entry_point_with_external_frozen_outputs(self):
        calls = []
        def execute(command, **kwargs):
            calls.append((command, kwargs))
            init = Path(command[command.index('-I') + 1])
            self.assertEqual(PROFILE_ASSERTIONS, init.read_text())
            for option in ('--project-cache-dir', '-I'):
                self.assertFalse(Path(command[command.index(option) + 1]).is_relative_to(ROOT))
            self.assertIn('-PverificationTargets=android', command)
            self.assertNotIn('--write-locks', command)
            self.assertIn('--rerun-tasks', command)
            modules = {'shared': ('shared',), 'androidApp': ('androidApp', 'shared'), 'ClimateData': ('ClimateData', 'shared', 'androidApp')}[kwargs['cwd'].name]
            return subprocess.CompletedProcess(command, 0, stdout='\n'.join(f'ANDROID_PROFILE {m} targets=android' for m in modules), stderr='')
        with patch('android_profile.verification_environment', return_value={}), patch('android_profile.subprocess.run', side_effect=execute), contextlib.redirect_stdout(io.StringIO()):
            configuration_android()
        self.assertEqual([ROOT / 'shared', ROOT / 'androidApp', ROOT], [k['cwd'] for _, k in calls])
        self.assertEqual(3, len({c[c.index('--project-cache-dir') + 1] for c, _ in calls}))

    def test_missing_assertions_and_gradle_failures_cannot_pass(self):
        for text in ('', 'BUILD SUCCESSFUL', 'ANDROID_PROFILE androidApp targets=android'):
            with self.assertRaises(VerificationError):
                check_profile_output(text, ('shared',))
        for result in (subprocess.CompletedProcess([], 1, stdout='', stderr='bad profile'), subprocess.CompletedProcess([], 0, stdout='BUILD SUCCESSFUL', stderr='')):
            with patch('android_profile.verification_environment', return_value={}), patch('android_profile.subprocess.run', return_value=result), self.assertRaises(VerificationError):
                configuration_android()

    def test_android_discovery_rejects_missing_mandatory_tests(self):
        with patch('verify.unittest.TestLoader.discover', return_value=unittest.TestSuite()), self.assertRaises(VerificationError):
            verify.architecture_android()

    def test_android_discovery_never_loads_browser_or_apple_test_modules(self):
        class Fixture(unittest.TestCase):
            def runTest(self):
                pass
        patterns = []
        def discover(*args, **kwargs):
            patterns.append(kwargs['pattern'])
            return unittest.TestSuite([Fixture()])
        with patch('verify.unittest.TestLoader.discover', side_effect=discover), patch('verify.run_tests'), patch('android_profile.configuration_android') as configuration:
            verify.architecture_android()
        self.assertEqual(['test_architecture.py', 'test_verify.py', 'test_android_koin.py', 'test_android_profile.py'], patterns)
        configuration.assert_called_once_with()
