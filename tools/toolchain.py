"""Android/web migration proof. Apple is certified separately by task 1.3."""
from pathlib import Path
import os
import re
import shutil
import subprocess
import sys
import tempfile

from verify import ROOT, VerificationError, check_junit


def require_artifact(paths: list[Path], label: str) -> None:
    if not any(path.is_file() and path.stat().st_size > 0 for path in paths):
        raise VerificationError(f"Missing or empty {label}")


def verification_environment() -> dict[str, str]:
    """Use a local JDK 17 without changing shell/system configuration or installing tools."""
    env = dict(os.environ, PYTHONDONTWRITEBYTECODE="1")
    java_home = env.get("JAVA_HOME")
    java = str(Path(java_home) / "bin/java") if java_home else shutil.which("java")
    if not java:
        raise VerificationError("JDK 17 is required")
    result = subprocess.run([java, "--version"], capture_output=True, text=True, check=True, timeout=15)
    if not re.search(r"^(?:openjdk|java) 17[.\s]", result.stdout, re.MULTILINE):
        if sys.platform != "darwin":
            raise VerificationError("Set JAVA_HOME to a local JDK 17")
        home = subprocess.run(["/usr/libexec/java_home", "-v", "17"], capture_output=True, text=True, check=True, timeout=15).stdout.strip()
        java = str(Path(home) / "bin/java")
        result = subprocess.run([java, "--version"], capture_output=True, text=True, check=True, timeout=15)
        if not re.search(r"^(?:openjdk|java) 17[.\s]", result.stdout, re.MULTILINE):
            raise VerificationError("Selected Java runtime is not JDK 17")
        env["JAVA_HOME"] = home
    if "CHROME_BIN" not in env and sys.platform == "darwin":
        chrome = Path("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")
        if chrome.is_file():
            env["CHROME_BIN"] = str(chrome)
    print("Verification JDK: " + result.stdout.splitlines()[0], flush=True)
    return env


def android_web() -> None:
    env = verification_environment()
    with tempfile.TemporaryDirectory(prefix="climate-android-web-") as temporary:
        output = Path(temporary).resolve()
        print("SCOPE Android/web; Apple compilation and tests deferred to task 1.3", flush=True)
        commands = [
            ("shared", ["assembleAndroidMain", "testAndroidHostTest"]),
            ("androidApp", ["assembleDebug", "testDebugUnitTest"]),
            ("webApp", ["jsBrowserDistribution", "jsBrowserTest"]),
        ]
        for module, tasks in commands:
            subprocess.run(
                [str(ROOT / "gradlew"), "--project-cache-dir", str(output / f"cache-{module}"),
                 f"-PverificationOutputRoot={output / 'build'}", "-PverificationTargets=android-web",
                 "--console=plain", "--rerun-tasks", "verifyToolchain", *tasks],
                cwd=ROOT / module, env=env,
                check=True, timeout=1200,
            )
        for module, task in [("shared", "testAndroidHostTest"), ("androidApp", "testDebugUnitTest"), ("webApp", "jsBrowserTest")]:
            count = check_junit(list((output / "build" / module / "test-results" / task).glob("*.xml")))
            print(f"{module}/{task}: {count} executed tests", flush=True)
        require_artifact(list((output / "build/shared/outputs/aar").glob("*.aar")), "shared AAR")
        require_artifact(list((output / "build/androidApp/outputs/apk/debug").glob("*.apk")), "Android APK")
        require_artifact(list((output / "build/webApp/dist/js/productionExecutable").glob("*.js")), "web JS bundle")


if __name__ == "__main__":
    if sys.argv[1:] != ["--java-profile"]:
        raise SystemExit("Usage: python3 -B tools/toolchain.py --java-profile")
    verification_environment()
