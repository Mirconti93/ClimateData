import contextlib
import io
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

import android_gates as gates
from android_koin import CLASSES
from verify import ROOT, VerificationError


def baseline(modules):
    return '\n'.join(f'ANDROID_PROFILE {m} targets=android\n' + (gates.TOOLCHAIN + '\nTOOLCHAIN agp=9.1.0' if m != 'ClimateData' else '') for m in modules)


class AndroidGatesTests(unittest.TestCase):
    def test_baseline_requires_actual_versions_and_each_included_build(self):
        modules = ('ClimateData', 'shared', 'androidApp')
        gates.check_baseline(baseline(modules), modules)
        for text in ('', baseline(modules).replace('java=17', 'java=25'), baseline(modules).replace('agp=9.1.0', 'agp=8.11.0'), baseline(('ClimateData', 'androidApp'))):
            with self.subTest(text=text), self.assertRaises(VerificationError):
                gates.check_baseline(text, modules)

    def test_standalone_and_composite_use_android_frozen_and_targeted_tests(self):
        def execute(command, **kwargs):
            output = Path(next(x.split('=', 1)[1] for x in command if x.startswith('-PverificationOutputRoot=')))
            self.assertFalse(output.is_relative_to(ROOT))
            self.assertIn('-PverificationTargets=android', command)
            self.assertIn('--rerun-tasks', command)
            self.assertIn('--no-configuration-cache', command)
            self.assertNotIn('--write-locks', command)
            self.assertNotIn('webApp', ' '.join(command))
            self.assertTrue(Path(command[command.index('-I') + 1]).is_file())
            entry = kwargs['cwd'].name
            modules = {'shared': ('shared',), 'androidApp': ('androidApp', 'shared'), 'ClimateData': ('ClimateData', 'shared', 'androidApp')}[entry]
            for module in ('shared', 'androidApp'):
                if (entry == 'shared' and module == 'shared') or (entry == 'androidApp' and module == 'androidApp') or entry == 'ClimateData':
                    task = 'testAndroidHostTest' if module == 'shared' else 'testDebugUnitTest'
                    classes = [gates.SHARED_CLASS] if module == 'shared' else CLASSES
                    for name in classes:
                        self.assertIn(name, command)
                    report = output / module / 'test-results' / task / 'report.xml'
                    report.parent.mkdir(parents=True)
                    report.write_text('<testsuite>' + ''.join(f'<testcase classname="{c}"/>' for c in classes) + '</testsuite>')
                    artifact = output / module / ('outputs/aar/shared.aar' if module == 'shared' else 'outputs/apk/debug/app.apk')
                    artifact.parent.mkdir(parents=True)
                    artifact.write_bytes(b'nonempty')
            return subprocess.CompletedProcess(command, 0, stdout=baseline(modules), stderr='')
        with tempfile.TemporaryDirectory() as temporary, patch('android_gates.subprocess.run', side_effect=execute) as run, contextlib.redirect_stdout(io.StringIO()):
            for index, entry in enumerate(('shared', 'androidApp', '.')):
                gates.build_android(entry, Path(temporary) / str(index), {})
            self.assertEqual(3, run.call_count)

    def test_build_failure_and_missing_reports_fail(self):
        for code in (1, 0):
            with tempfile.TemporaryDirectory() as temporary, patch('android_gates.subprocess.run', return_value=subprocess.CompletedProcess([], code, stdout=baseline(('shared',)), stderr='failure')):
                with self.assertRaises(VerificationError):
                    gates.build_android('shared', Path(temporary) / 'new', {})

    def test_shared_report_requires_expected_executed_class(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / 'report.xml'
            for xml in ('<testsuite/>', '<testsuite><testcase classname="wrong"/></testsuite>', f'<testsuite><testcase classname="{gates.SHARED_CLASS}"><skipped/></testcase></testsuite>'):
                path.write_text(xml)
                with self.assertRaises(VerificationError):
                    gates.shared_reports([path])

    def test_toolchain_probes_all_entries_and_stops_on_failure(self):
        with patch('android_gates.runner_checks'), patch('android_gates.verification_environment', return_value={}), patch('android_gates.build_android') as build:
            gates.toolchain_android()
            self.assertEqual(['shared', 'androidApp', '.'], [call.args[0] for call in build.call_args_list])
        with patch('android_gates.runner_checks'), patch('android_gates.verification_environment', return_value={}), patch('android_gates.build_android', side_effect=VerificationError('bad version')) as build:
            with self.assertRaises(VerificationError):
                gates.toolchain_android()
            self.assertEqual(1, build.call_count)

    def test_smoke_requires_both_devices_and_selects_android_profile(self):
        with patch('android_gates.runner_checks'), patch('android_gates.verification_environment', return_value={}), patch('android_gates.required_devices', return_value=['api26', 'api36']), patch('android_gates.build_android') as build, patch('android_gates.smoke') as smoke:
            gates.integration_smoke_android()
            self.assertEqual('androidApp', build.call_args.args[0])
            smoke.assert_called_once_with(['api26', 'api36'], verification_targets='android')
        with patch('android_gates.runner_checks'), patch('android_gates.verification_environment', return_value={}), patch('android_gates.required_devices', side_effect=VerificationError('missing runtime')), patch('android_gates.build_android') as build:
            with self.assertRaises(VerificationError):
                gates.integration_smoke_android()
            build.assert_not_called()

    def test_ui_build_profile_and_missing_apk_are_checked(self):
        from android_smoke import smoke
        from test_android_smoke import hierarchy
        for profile in ('android', 'android-web'):
            for missing_apk in (False, True):
                builds = []
                information_open = set()
                sentinel_seen = set()
                def execute(command, **kwargs):
                    if command[0] == str(ROOT / 'gradlew'):
                        builds.append(command)
                        self.assertIn(f'-PverificationTargets={profile}', command)
                        self.assertEqual(profile == 'android', '-I' in command)
                        if not missing_apk:
                            output = Path(next(x.split('=', 1)[1] for x in command if x.startswith('-PverificationOutputRoot=')))
                            apk = output / 'androidApp/outputs/apk/debug/app.apk'
                            apk.parent.mkdir(parents=True)
                            apk.write_bytes(b'APK')
                        return subprocess.CompletedProcess(command, 0, stdout='')
                    if 'ro.build.version.sdk' in command:
                        text = '26' if command[2] == 'api26' else '36'
                    elif 'sys.boot_completed' in command:
                        text = '1'
                    elif 'install' in command:
                        text = 'Success'
                    elif 'start' in command:
                        text = 'Status: ok'
                    elif 'tap' in command:
                        self.assertEqual(['60', '40'], command[-2:])
                        information_open.add(command[2])
                        text = ''
                    elif 'uiautomator' in command:
                        if command[2] in information_open:
                            text = hierarchy()
                            sentinel_seen.add(command[2])
                        else:
                            text = ('<?xml version="1.0"?><hierarchy><node package="com.climatedata.android" '
                                    'resource-id="home_information" clickable="true" bounds="[10,20][110,60]"/></hierarchy>')
                    else:
                        text = ''
                    return subprocess.CompletedProcess(command, 0, stdout=text)
                with self.subTest(profile=profile, missing_apk=missing_apk), patch('android_smoke.verification_environment', return_value={'ANDROID_HOME': '/sdk'}), patch('android_smoke.subprocess.run', side_effect=execute), contextlib.redirect_stdout(io.StringIO()):
                    if missing_apk:
                        with self.assertRaises(VerificationError):
                            smoke(['api26', 'api36'], verification_targets=profile)
                    else:
                        smoke(['api26', 'api36'], verification_targets=profile)
                        self.assertEqual({'api26', 'api36'}, information_open)
                        self.assertEqual(information_open, sentinel_seen)
                    self.assertEqual(1, len(builds))

    def test_missing_runner_tests_fail(self):
        with patch('android_gates.unittest.TestLoader.discover', return_value=unittest.TestSuite()), self.assertRaises(VerificationError):
            gates.runner_checks()
