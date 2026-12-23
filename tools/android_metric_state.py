"""Targeted Android presentation host proofs; no emulator or UI claim."""
from pathlib import Path
import subprocess
import tempfile
import time
import unittest
from android_gates import check_baseline
from android_profile import PROFILE_ASSERTIONS
from domain import check_android_reports
from toolchain import verification_environment
from verify import ROOT, VerificationError, run_tests


def host_tests(test_class, env):
    with tempfile.TemporaryDirectory(prefix='climate-android-metric-state-') as temporary:
        output = Path(temporary).resolve()
        init = output / 'profile.gradle'
        init.write_text(PROFILE_ASSERTIONS)
        reports = output / 'build/androidApp/test-results/testDebugUnitTest'
        started = time.time_ns()
        result = subprocess.run([
            str(ROOT / 'gradlew'), '--project-cache-dir', str(output / 'cache'),
            f"-PverificationOutputRoot={output / 'build'}", '-PverificationTargets=android',
            '--no-configuration-cache', '--console=plain', '--rerun-tasks', '-I', str(init),
            'verifyAndroidProfile', ':shared:verifyAndroidProfile', 'verifyToolchain', ':shared:verifyToolchain',
            'testDebugUnitTest', '--tests', f'com.climatedata.{test_class}',
        ], cwd=ROOT / 'androidApp', env=env, capture_output=True, text=True, timeout=600)
        if result.returncode:
            raise VerificationError(f'Android metric-state build failed:\n{result.stdout}\n{result.stderr}')
        check_baseline(result.stdout, ('androidApp', 'shared'))
        count = check_android_reports(list(reports.glob('*.xml')), test_class, reports, started)
        print(f'{test_class}: {count} executed host tests; UI not certified', flush=True)


def android_metric_state():
    tests = unittest.TestLoader().discover(str(ROOT / 'tools/tests'), pattern='test_android_metric_state.py')
    if tests.countTestCases() == 0:
        raise VerificationError('Missing metric-state runner tests')
    run_tests(tests)
    env = verification_environment()
    for test_class in ('android.presentation.AndroidMetricStateTest', 'android.presentation.AndroidComparisonFlowTest', 'android.presentation.AndroidQueryFlowTest'):
        host_tests(test_class, env)
