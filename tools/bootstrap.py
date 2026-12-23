"""Android graph proof: shared/Android host tests and platform Instrumentation on API 26/36."""
from pathlib import Path
import re
import subprocess
import tempfile
import time
import unittest

from android_gates import check_baseline
from android_koin import required_devices
from android_profile import PROFILE_ASSERTIONS
from domain import targeted_android, check_android_reports
from toolchain import verification_environment, require_artifact
from verify import ROOT, VerificationError, run_tests

CASES = {'realOkHttpFactory', 'isolatedGraphs', 'viewModelCancellation'}
RUNNER = 'com.climatedata.android.test/com.climatedata.android.bootstrap.AndroidBootstrapInstrumentation'


def check_instrumentation(text: str, cases=CASES, prefix='bootstrap') -> None:
    key = re.escape(prefix)
    passed = re.findall(rf'^INSTRUMENTATION_STATUS: {key}_pass=(\w+)\s*$', text, re.MULTILINE)
    if set(passed) != cases or len(passed) != len(cases):
        raise VerificationError(f'Missing, duplicate or unexpected Android {prefix} cases:\n{text[-12000:]}')
    if re.findall(rf'^INSTRUMENTATION_RESULT: {key}_tests=(\d+)\s*$', text, re.MULTILINE) != [str(len(cases))] or re.findall(r'^INSTRUMENTATION_CODE: (-?\d+)\s*$', text, re.MULTILINE) != ['-1']:
        raise VerificationError(f'Android {prefix} instrumentation did not finish successfully:\n{text[-12000:]}')
    if any(token in text for token in (f'{prefix}_failure', 'INSTRUMENTATION_FAILED', 'INSTRUMENTATION_ABORTED', 'Process crashed', 'Error:')):
        raise VerificationError(f'Failed Android {prefix} instrumentation:\n{text[-12000:]}')


def single_apk(directory: Path) -> Path:
    apks = list(directory.glob('*.apk'))
    require_artifact(apks, 'bootstrap APK')
    if len(apks) != 1:
        raise VerificationError('Expected exactly one bootstrap APK')
    return apks[0]


def instrumented_android(test_pattern='test_bootstrap.py', shared_class='BootstrapTest',
                         host_class='android.bootstrap.AndroidBootstrapTest', runner=RUNNER, cases=CASES, prefix='bootstrap', instrumentation_args=(), instrumentation_timeout=None) -> None:
    tests = unittest.TestLoader().discover(str(ROOT / 'tools/tests'), pattern=test_pattern)
    if tests.countTestCases() == 0:
        raise VerificationError('Missing bootstrap runner tests')
    run_tests(tests)
    env = verification_environment()
    serials = required_devices(env)
    sdk = env.get('ANDROID_HOME') or env.get('ANDROID_SDK_ROOT')
    adb = str(Path(sdk) / 'platform-tools/adb')
    def device(serial, *args, timeout=30):
        return subprocess.run([adb, '-s', serial, *args], env=env, capture_output=True, text=True, check=True, timeout=timeout).stdout
    for serial in serials:
        if device(serial, 'shell', 'getprop', 'sys.boot_completed').strip() != '1':
            raise VerificationError(f'{serial}: Android boot not complete')
    if shared_class is not None:
        targeted_android(shared_class, prefix)
    with tempfile.TemporaryDirectory(prefix='climate-bootstrap-android-') as temporary:
        output = Path(temporary).resolve()
        init = output / 'profile.gradle'
        init.write_text(PROFILE_ASSERTIONS)
        started = time.time_ns()
        result = subprocess.run([
            str(ROOT / 'gradlew'), '--project-cache-dir', str(output / 'cache'),
            f"-PverificationOutputRoot={output / 'build'}", '-PverificationTargets=android',
            '--no-configuration-cache', '--console=plain', '--rerun-tasks', '-I', str(init),
            'verifyAndroidProfile', ':shared:verifyAndroidProfile', 'verifyToolchain', ':shared:verifyToolchain',
            'verifyAndroidKoin', 'assembleDebug', 'assembleDebugAndroidTest', 'testDebugUnitTest',
            '--tests', f'com.climatedata.{host_class}',
        ], cwd=ROOT / 'androidApp', env=env, capture_output=True, text=True, timeout=900)
        if result.returncode:
            raise VerificationError(f'Android bootstrap build failed:\n{result.stdout}\n{result.stderr}')
        check_baseline(result.stdout, ('androidApp', 'shared'))
        reports = output / 'build/androidApp/test-results/testDebugUnitTest'
        count = check_android_reports(list(reports.glob('*.xml')), host_class, reports, started)
        print(f'{host_class}: {count} host tests executed', flush=True)
        app = single_apk(output / 'build/androidApp/outputs/apk/debug')
        test = single_apk(output / 'build/androidApp/outputs/apk/androidTest/debug')
        observed_apis = set()
        for serial in serials:
            api = device(serial, 'shell', 'getprop', 'ro.build.version.sdk').strip()
            if api not in {'26', '36'} or api in observed_apis:
                raise VerificationError(f'Unexpected or duplicate Android API {api}')
            observed_apis.add(api)
            for apk in (app, test):
                if 'Success' not in device(serial, 'install', '-r', '-t', str(apk), timeout=120):
                    raise VerificationError(f'{serial}: APK installation failed')
            try:
                registered = device(serial, 'shell', 'pm', 'list', 'instrumentation')
                if runner not in registered:
                    raise VerificationError(f'Instrumentation component not registered: {runner}')
                text = device(serial, 'shell', 'am', 'instrument', '-w', '-r', *instrumentation_args, runner, timeout=instrumentation_timeout or (600 if prefix == 'comparison' else 300 if prefix == 'query' else 120))
                (output / f'instrumentation-api-{api}.txt').write_text(text)
                check_instrumentation(text, cases, prefix)
                print(f'Android API {api}: {len(cases)} {prefix} instrumentation cases passed', flush=True)
            finally:
                device(serial, 'shell', 'am', 'force-stop', 'com.climatedata.android')
                device(serial, 'shell', 'am', 'force-stop', 'com.climatedata.android.test')
        if observed_apis != {'26', '36'}:
            raise VerificationError('Incomplete Android bootstrap API matrix')


def bootstrap_android() -> None:
    instrumented_android()
