"""Android release build and integration proofs; historical gates stay unchanged."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from android_koin import CLASSES, check_reports, required_devices
from android_profile import PROFILE_ASSERTIONS, check_profile_output
from android_smoke import smoke
from toolchain import require_artifact, verification_environment
from verify import ROOT, VerificationError, check_junit, read_xml, run_tests

SHARED_CLASS = "com.climatedata.AppInfoTest"
TOOLCHAIN = "TOOLCHAIN gradle=9.5.1 java=17 kotlin=2.4.21"


def runner_checks() -> None:
    loader = unittest.TestLoader()
    suite = unittest.TestSuite()
    for module in ("test_toolchain", "test_android_smoke", "test_android_koin", "test_android_gates"):
        tests = loader.discover(str(ROOT / "tools/tests"), pattern=f"{module}.py")
        if tests.countTestCases() == 0:
            raise VerificationError(f"Missing mandatory runner tests: {module}")
        suite.addTests(tests)
    run_tests(suite)


def check_baseline(text: str, modules: tuple[str, ...]) -> None:
    check_profile_output(text, modules)
    android_modules = sum(name in {"shared", "androidApp"} for name in modules)
    if text.splitlines().count(TOOLCHAIN) != android_modules or text.splitlines().count("TOOLCHAIN agp=9.1.0") != android_modules:
        raise VerificationError("Missing or wrong resolved Gradle/JDK/Kotlin/AGP versions")


def shared_reports(paths: list[Path]) -> int:
    count = check_junit(paths)
    cases = [case for path in paths for case in read_xml(path).iter('testcase')]
    if {case.get('classname') for case in cases} != {SHARED_CLASS} or any(case.find('skipped') is not None for case in cases):
        raise VerificationError("Expected executed AppInfoTest only, without skips")
    return count


def build_android(entry: str, output: Path, env: dict[str, str]) -> None:
    """One fresh output per standalone/composite entry point; targeted tests only."""
    if output.resolve().is_relative_to(ROOT):
        raise VerificationError("Build outputs must be outside the repository")
    output.mkdir(parents=True, exist_ok=False)
    init = output / 'profile.gradle'
    init.write_text(PROFILE_ASSERTIONS)
    modules = {'shared': ('shared',), 'androidApp': ('androidApp', 'shared'), '.': ('ClimateData', 'shared', 'androidApp')}[entry]
    tasks = []
    for module in modules:
        prefix = f":{module}:" if entry == '.' and module != 'ClimateData' else (":shared:" if entry == 'androidApp' and module == 'shared' else '')
        tasks.append(prefix + 'verifyAndroidProfile')
        if module in {'shared', 'androidApp'}:
            tasks.append(prefix + 'verifyToolchain')
    if entry in {'shared', '.'}:
        prefix = ':shared:' if entry == '.' else ''
        tasks += [prefix + 'assembleAndroidMain', prefix + 'testAndroidHostTest', '--tests', SHARED_CLASS]
    if entry in {'androidApp', '.'}:
        prefix = ':androidApp:' if entry == '.' else ''
        tasks += [prefix + 'verifyAndroidKoin', prefix + 'assembleDebug', prefix + 'testDebugUnitTest']
        for name in sorted(CLASSES):
            tasks += ['--tests', name]
    result = subprocess.run(
        [str(ROOT / 'gradlew'), '--project-cache-dir', str(output / 'cache'),
         f"-PverificationOutputRoot={output / 'build'}", '-PverificationTargets=android',
         '--no-configuration-cache', '--console=plain', '--rerun-tasks', '-I', str(init), *tasks],
        cwd=ROOT / entry, env=env, capture_output=True, text=True, timeout=600,
    )
    if result.returncode:
        raise VerificationError(f"Android build failed ({entry}):\n{result.stdout}\n{result.stderr}")
    check_baseline(result.stdout, modules)
    if entry in {'shared', '.'}:
        count = shared_reports(list((output / 'build/shared/test-results/testAndroidHostTest').glob('*.xml')))
        require_artifact(list((output / 'build/shared/outputs/aar').glob('*.aar')), 'shared AAR')
        print(f'{entry}: {count} shared AppInfo tests executed', flush=True)
    if entry in {'androidApp', '.'}:
        count = check_reports(list((output / 'build/androidApp/test-results/testDebugUnitTest').glob('*.xml')))
        require_artifact(list((output / 'build/androidApp/outputs/apk/debug').glob('*.apk')), 'Android APK')
        print(f'{entry}: {count} Koin/MVI tests executed', flush=True)
    print(f'Android baseline/build verified: {entry}', flush=True)


def toolchain_android() -> None:
    runner_checks()
    env = verification_environment()
    with tempfile.TemporaryDirectory(prefix='climate-toolchain-android-') as temporary:
        for index, entry in enumerate(('shared', 'androidApp', '.')):
            build_android(entry, Path(temporary).resolve() / str(index), env)


def integration_smoke_android() -> None:
    runner_checks()
    env = verification_environment()
    serials = required_devices(env)
    with tempfile.TemporaryDirectory(prefix='climate-integration-android-') as temporary:
        build_android('androidApp', Path(temporary).resolve() / 'app', env)
    smoke(serials, verification_targets='android')
