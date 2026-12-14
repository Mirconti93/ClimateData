"""Targeted shared-domain proofs; complete Native suites are implemented in gate 9.1."""
from pathlib import Path
import subprocess
import tempfile

from toolchain import verification_environment
from verify import ROOT, VerificationError, check_junit, read_xml


def check_targeted_reports(paths: list[Path], test_class: str) -> int:
    count = check_junit(paths)
    cases = [case for path in paths for case in read_xml(path).iter("testcase")]
    if any(case.find("skipped") is not None for case in cases):
        raise VerificationError("Targeted domain tests must not be skipped")
    if not cases or any(test_class not in case.get("classname", "") for case in cases):
        raise VerificationError(f"Expected only executed {test_class} tests")
    return count


def validation_android_web() -> None:
    targeted_android_web("QueryValidationTest", "validation")


def calendar_android_web() -> None:
    targeted_android_web("ComparisonPlanTest", "calendar")


def weather_android_web() -> None:
    targeted_android_web("WeatherSemanticsTest", "weather")


def targeted_android_web(test_class: str, label: str) -> None:
    env = verification_environment()
    with tempfile.TemporaryDirectory(prefix=f"climate-domain-{label}-") as temporary:
        output = Path(temporary).resolve()
        print(f"SCOPE domain {label} Android/JVM and JS browser only; Native pending gate 9.1", flush=True)
        for task in ("testAndroidHostTest", "jsBrowserTest"):
            subprocess.run([
                str(ROOT / "gradlew"), "--project-cache-dir", str(output / "cache"),
                f"-PverificationOutputRoot={output / 'build'}", "-PverificationTargets=android-web",
                "--console=plain", "--rerun-tasks", "verifyToolchain", task,
                "--tests", f"com.climatedata.{test_class}",
            ], cwd=ROOT / "shared", env=env, check=True, timeout=600)
            count = check_targeted_reports(
                list((output / "build/shared/test-results" / task).glob("*.xml")), test_class)
            print(f"{task}: {count} executed {test_class} tests", flush=True)
