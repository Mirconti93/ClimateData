"""Read-only production-bundle smoke on all three Playwright engines."""
from functools import partial
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
from threading import Thread

from toolchain import require_artifact, verification_environment
from verify import ROOT, VerificationError

ENGINES = {"chromium", "firefox", "webkit"}


def check_report(path: Path) -> int:
    if not path.is_file():
        raise VerificationError("Missing Playwright report")
    report = json.loads(path.read_text())
    if report.get("errors"):
        raise VerificationError("Playwright runner errors")
    tests = []

    def collect(suites):
        for suite in suites:
            for spec in suite.get("specs", []):
                tests.extend(spec.get("tests", []))
            collect(suite.get("suites", []))
    collect(report.get("suites", []))
    if not tests or {test.get("projectName") for test in tests} != ENGINES:
        raise VerificationError("All three browser engines must execute tests")
    for test in tests:
        results = test.get("results", [])
        if test.get("expectedStatus") != "passed" or not results or any(result.get("status") != "passed" for result in results):
            raise VerificationError("Failed, skipped or unexecuted Playwright test")
    return len(tests)


def prepare_playwright(directory: Path, env: dict[str, str]) -> Path:
    if directory.resolve().is_relative_to(ROOT):
        raise VerificationError("Playwright dependencies and outputs must remain outside the repository")
    directory.mkdir()
    for name in ("package.json", "package-lock.json", "playwright.config.cjs", "integration-smoke.spec.cjs"):
        shutil.copyfile(ROOT / "webApp/e2e" / name, directory / name)
    subprocess.run(["npm", "ci", "--ignore-scripts", "--no-audit", "--no-fund"], cwd=directory,
                   env=env, check=True, timeout=180)
    # No install command here: missing browsers fail; downloads are explicit implementation work.
    subprocess.run(["node", "-e", "const p=require('playwright');const fs=require('fs');for(const b of ['chromium','firefox','webkit']){if(!fs.existsSync(p[b].executablePath()))throw Error('Missing browser '+b)}"],
                   cwd=directory, env=env, check=True, timeout=30)
    return directory / "node_modules/@playwright/test/cli.js"


def web_smoke() -> None:
    env = dict(verification_environment(), PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD="1")
    with tempfile.TemporaryDirectory(prefix="climate-web-smoke-") as temporary:
        output = Path(temporary).resolve()
        cli = prepare_playwright(output / "e2e", env)
        subprocess.run([str(ROOT / "gradlew"), "--project-cache-dir", str(output / "cache"),
                        f"-PverificationOutputRoot={output / 'build'}", "-PverificationTargets=android-web",
                        "--console=plain", "--rerun-tasks", "verifyToolchain", "jsBrowserDistribution"],
                       cwd=ROOT / "webApp", env=env, check=True, timeout=900)
        bundle = output / "build/webApp/dist/js/productionExecutable"
        require_artifact([bundle / "index.html", bundle / "webApp.js"], "web distribution")
        if not (bundle / "index.html").is_file() or not (bundle / "webApp.js").is_file() or (bundle / "webApp.js").stat().st_size == 0:
            raise VerificationError("Missing production HTML or JS entry point")
        server = ThreadingHTTPServer(("127.0.0.1", 0), partial(SimpleHTTPRequestHandler, directory=str(bundle)))
        thread = Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            env.update(CLIMATE_WEB_URL=f"http://127.0.0.1:{server.server_port}",
                       CLIMATE_E2E_RESULT=str(output / "playwright.json"), CLIMATE_E2E_OUTPUT=str(output / "browser-results"))
            subprocess.run(["node", str(cli), "test"], cwd=output / "e2e", env=env, check=True, timeout=300)
            count = check_report(output / "playwright.json")
            print(f"Web production smoke: {count} executed tests across Chromium/Firefox/WebKit", flush=True)
        finally:
            server.shutdown()
            server.server_close()
            thread.join(timeout=10)


def integration_smoke_android_web() -> None:
    from android_koin import android_koin_mvi
    android_koin_mvi()
    web_smoke()
    print("SCOPE Android API 26/36 and Chromium/Firefox/WebKit; Apple remains pending gate 1.3", flush=True)
