#!/usr/bin/env python3
"""Read-only task proofs. Additional suites must be implemented, never skipped."""
from __future__ import annotations

import os
from pathlib import Path
import subprocess
import sys
import unittest
import xml.etree.ElementTree as ET

sys.dont_write_bytecode = True
if __name__ == "__main__":
    # Helpers imported by proof modules must share this exception/suite identity.
    sys.modules["verify"] = sys.modules[__name__]
ROOT = Path(__file__).resolve().parents[1]


class VerificationError(Exception):
    pass


def require_success(result: unittest.TestResult) -> None:
    executed = result.testsRun - len(result.skipped)
    if executed <= 0 or not result.wasSuccessful() or result.unexpectedSuccesses:
        raise VerificationError(f"Invalid test result: executed={executed}, failures={len(result.failures)}, errors={len(result.errors)}")


def run_tests(suite: unittest.TestSuite, stream=None) -> int:
    result = unittest.TextTestRunner(stream=stream or sys.stderr, verbosity=2).run(suite)
    require_success(result)
    return result.testsRun - len(result.skipped)


def read_xml(path: Path) -> ET.Element:
    # Reports are local build outputs, but still reject DTD/entity expansion.
    raw = path.read_bytes()
    if len(raw) > 10_000_000 or b"\x00" in raw or b"<!DOCTYPE" in raw.upper() or b"<!ENTITY" in raw.upper():
        raise VerificationError(f"Unsafe or oversized XML: {path}")
    return ET.fromstring(raw)


def check_junit(paths: list[Path]) -> int:
    """Consume reports only from a new, per-invocation output directory."""
    if not paths:
        raise VerificationError("Missing JUnit reports")
    count = 0
    for path in paths:
        root = read_xml(path)
        cases = list(root.iter("testcase"))
        if list(root.iter("failure")) or list(root.iter("error")):
            raise VerificationError(f"Failed JUnit report: {path}")
        count += sum(case.find("skipped") is None for case in cases)
    if count == 0:
        raise VerificationError("No executed JUnit tests")
    return count


def gradle_command(output: Path, *tasks: str) -> list[str]:
    output = output.resolve()
    if output.is_relative_to(ROOT):
        raise VerificationError("Build outputs must be outside the repository")
    return [str(ROOT / "gradlew"), "--project-cache-dir", str(output / "cache"),
            f"-PverificationOutputRoot={output / 'build'}", "--rerun-tasks",
            "--console=plain", *tasks]


def run_command(command: list[str], output: Path, timeout: int = 300) -> None:
    env = dict(os.environ, PYTHONDONTWRITEBYTECODE="1", TMPDIR=str(output))
    subprocess.run(command, cwd=ROOT, env=env, check=True, timeout=timeout)


def architecture() -> None:
    # Python tests execute real structural assertions plus negative mutations.
    loader = unittest.TestLoader()
    tests = loader.discover(str(ROOT / "tools" / "tests"), pattern="test_*.py")
    run_tests(tests)


def toolchain_android_web() -> None:
    from toolchain import android_web
    android_web()


def domain_validation_android_web() -> None:
    from domain import validation_android_web
    validation_android_web()


def domain_calendar_android_web() -> None:
    from domain import calendar_android_web
    calendar_android_web()


def domain_weather_android_web() -> None:
    from domain import weather_android_web
    weather_android_web()


def android_koin_mvi() -> None:
    from android_koin import android_koin_mvi as execute
    execute()


def integration_smoke_android_web() -> None:
    from web_smoke import integration_smoke_android_web as execute
    execute()


SUITES = {
    "architecture": architecture,
    "toolchain-android-web": toolchain_android_web,
    "domain-validation-android-web": domain_validation_android_web,
    "domain-calendar-android-web": domain_calendar_android_web,
    "domain-weather-android-web": domain_weather_android_web,
    "android-koin-mvi": android_koin_mvi,
    "integration-smoke-android-web": integration_smoke_android_web,
}


def main(args: list[str] | None = None) -> int:
    args = sys.argv[1:] if args is None else args
    if len(args) != 1 or args[0] not in SUITES:
        print("FAIL unknown or unimplemented suite; available: " + ", ".join(SUITES), file=sys.stderr)
        return 2
    name = args[0]
    try:
        SUITES[name]()
    except (VerificationError, OSError, ValueError, ET.ParseError, subprocess.SubprocessError) as error:
        print(f"FAIL {name}: {error}", file=sys.stderr)
        return 1
    print(f"PASS {name}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
