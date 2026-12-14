"""Android-only Koin/MVI gate: targeted JVM tests and real UI on API 26 and 36."""
import os
from pathlib import Path
import subprocess
import tempfile

from android_smoke import smoke
from toolchain import verification_environment
from verify import ROOT, VerificationError, check_junit, read_xml

CLASSES = {"com.climatedata.android.di.AndroidKoinGraphTest", "com.climatedata.android.presentation.HomeMviTest"}


def required_devices(env: dict[str, str]) -> list[str]:
    sdk = env.get("ANDROID_HOME") or env.get("ANDROID_SDK_ROOT")
    if not sdk:
        raise VerificationError("Set ANDROID_HOME to the existing SDK")
    adb = str(Path(sdk) / "platform-tools/adb")
    result = subprocess.run([adb, "devices"], env=env, check=True, capture_output=True, text=True, timeout=15)
    selected = {}
    for line in result.stdout.splitlines():
        parts = line.split()
        if len(parts) == 2 and parts[1] == "device":
            api = subprocess.run([adb, "-s", parts[0], "shell", "getprop", "ro.build.version.sdk"], env=env,
                                 check=True, capture_output=True, text=True, timeout=15).stdout.strip()
            if api in {"26", "36"}:
                selected.setdefault(api, parts[0])
    if set(selected) != {"26", "36"}:
        raise VerificationError(f"Running Android API 26 and 36 required; found {sorted(selected)}")
    return [selected["26"], selected["36"]]


def check_reports(paths: list[Path]) -> int:
    count = check_junit(paths)
    cases = [case for path in paths for case in read_xml(path).iter("testcase")]
    if {case.get("classname") for case in cases} != CLASSES or any(case.find("skipped") is not None for case in cases):
        raise VerificationError("Both targeted Koin/MVI classes must execute, without skips or unrelated tests")
    return count


def android_koin_mvi() -> None:
    env = verification_environment()
    serials = required_devices(env)
    with tempfile.TemporaryDirectory(prefix="climate-koin-mvi-") as temporary:
        output = Path(temporary).resolve()
        command = [str(ROOT / "gradlew"), "--project-cache-dir", str(output / "cache"),
                   f"-PverificationOutputRoot={output / 'build'}", "-PverificationTargets=android-web",
                   "--console=plain", "--rerun-tasks", "verifyToolchain", "verifyAndroidKoin", "assembleDebug", "testDebugUnitTest"]
        for name in sorted(CLASSES):
            command += ["--tests", name]
        subprocess.run(command, cwd=ROOT / "androidApp", env=env, check=True, timeout=900)
        count = check_reports(list((output / "build/androidApp/test-results/testDebugUnitTest").glob("*.xml")))
        print(f"Android Koin/MVI: {count} targeted JVM tests executed", flush=True)
    smoke(serials)
    print("SCOPE Android Koin/MVI only; browser/Apple/Native gates remain pending", flush=True)
