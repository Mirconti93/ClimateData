#!/usr/bin/env python3
"""Partial Android UI proof; never certifies the complete Android/web task."""
from __future__ import annotations

import argparse
import re
from pathlib import Path
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET

from toolchain import require_artifact, verification_environment
from verify import ROOT, VerificationError

PACKAGE = "com.climatedata.android"
# Independent UI expectations: do not obtain expected values from production at runtime.
EXPECTED = {
    "ClimateData",
    "Confronta il meteo giornaliero con gli anni precedenti. "
    "La ricerca delle località e i dati Open-Meteo non sono ancora disponibili.",
}


def hierarchy_nodes(output: str):
    if len(output) > 10_000_000 or "\x00" in output:
        raise VerificationError("Unsafe or oversized UI hierarchy")
    start = output.find("<?xml")
    end = output.rfind("</hierarchy>")
    if start < 0 or end < 0:
        raise VerificationError("Missing Android UI hierarchy")
    xml = output[start:end + len("</hierarchy>")]
    if "<!DOCTYPE" in xml.upper() or "<!ENTITY" in xml.upper():
        raise VerificationError("Unsafe UI hierarchy")
    return list(ET.fromstring(xml).iter("node"))


def information_button_center(output: str) -> tuple[int, int]:
    for node in hierarchy_nodes(output):
        if node.get("package") == PACKAGE and node.get("resource-id", "").split("/")[-1] == "home_information" and node.get("clickable") == "true":
            match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
            if match:
                left, top, right, bottom = map(int, match.groups())
                if right > left and bottom > top:
                    return ((left + right) // 2, (top + bottom) // 2)
    raise VerificationError("Initial search home has no usable information action")


def assert_sentinel(output: str) -> None:
    texts = {node.get("text") for node in hierarchy_nodes(output) if node.get("package") == PACKAGE}
    if not EXPECTED.issubset(texts):
        raise VerificationError(f"Shared sentinel not rendered by {PACKAGE}: {texts}")


def smoke(serials: list[str], *, verification_targets: str = "android-web") -> None:
    if verification_targets not in {"android-web", "android"}:
        raise VerificationError("Unsupported Android smoke profile")
    if not serials:
        raise VerificationError("At least one device is required")
    env = verification_environment()
    sdk = env.get("ANDROID_HOME") or env.get("ANDROID_SDK_ROOT")
    if not sdk:
        raise VerificationError("Set ANDROID_HOME to the existing SDK")
    adb = str(Path(sdk) / "platform-tools/adb")

    def device(serial: str, *args: str, timeout: int = 60) -> str:
        return subprocess.run([adb, "-s", serial, *args], env=env, check=True,
                              text=True, capture_output=True, timeout=timeout).stdout

    versions = {}
    for serial in serials:
        api = device(serial, "shell", "getprop", "ro.build.version.sdk").strip()
        if api not in {"26", "36"}:
            raise VerificationError(f"{serial}: required API 26 or 36, got {api!r}")
        if device(serial, "shell", "getprop", "sys.boot_completed").strip() != "1":
            raise VerificationError(f"{serial}: boot not completed")
        versions[serial] = api

    with tempfile.TemporaryDirectory(prefix="climate-android-ui-") as temporary:
        output = Path(temporary).resolve()
        profile_args = []
        if verification_targets == "android":
            from android_profile import PROFILE_ASSERTIONS
            init = output / "profile.gradle"
            init.write_text(PROFILE_ASSERTIONS)
            profile_args = ["-I", str(init), "verifyAndroidProfile", ":shared:verifyAndroidProfile"]
        subprocess.run([
            str(ROOT / "gradlew"), "--project-cache-dir", str(output / "cache"),
            f"-PverificationOutputRoot={output / 'build'}", f"-PverificationTargets={verification_targets}",
            "--no-configuration-cache", "--console=plain", "--rerun-tasks", *profile_args, "verifyToolchain", "assembleDebug",
        ], cwd=ROOT / "androidApp", env=env, check=True, timeout=1200)
        apks = list((output / "build/androidApp/outputs/apk/debug").glob("*.apk"))
        require_artifact(apks, "Android debug APK")
        if len(apks) != 1:
            raise VerificationError("Expected exactly one debug APK")
        for serial, api in versions.items():
            install = device(serial, "install", "-r", str(apks[0]), timeout=120)
            if "Success" not in install:
                raise VerificationError(f"Install failed: {install}")
            device(serial, "shell", "am", "force-stop", PACKAGE)
            try:
                launch = device(serial, "shell", "am", "start", "-W", "-n", f"{PACKAGE}/.MainActivity")
                if "Status: ok" not in launch or "Error" in launch:
                    raise VerificationError(f"Launch failed: {launch}")
                deadline = time.monotonic() + 30
                while True:
                    hierarchy = device(serial, "exec-out", "uiautomator", "dump", "/dev/tty")
                    try:
                        x, y = information_button_center(hierarchy)
                        device(serial, "shell", "input", "tap", str(x), str(y))
                        break
                    except (VerificationError, ET.ParseError):
                        if time.monotonic() >= deadline:
                            raise
                        time.sleep(1)
                deadline = time.monotonic() + 30
                while True:
                    hierarchy = device(serial, "exec-out", "uiautomator", "dump", "/dev/tty")
                    try:
                        assert_sentinel(hierarchy)
                        break
                    except (VerificationError, ET.ParseError):
                        if time.monotonic() >= deadline:
                            raise
                        time.sleep(1)
                print(f"PASS Android UI API {api} ({serial}): launched search home, opened information and rendered shared sentinel", flush=True)
            finally:
                device(serial, "shell", "am", "force-stop", PACKAGE)
    if verification_targets == "android-web":
        print("PARTIAL ONLY: this Android-only command does not certify task 1.2; browsers/Apple are outside its scope")
    else:
        print("SCOPE Android UI API 26/36 only; no web/Apple/Native certification")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--serial", action="append", required=True, help="Running API 26/36 device; may be repeated")
    args = parser.parse_args()
    try:
        smoke(list(dict.fromkeys(args.serial)))
    except (VerificationError, OSError, ValueError, ET.ParseError, subprocess.SubprocessError) as error:
        parser.exit(1, f"FAIL Android UI: {error}\n")
