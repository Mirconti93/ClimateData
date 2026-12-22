"""Configuration-only Android proof: no compilation or deferred runtime execution."""
from pathlib import Path
import subprocess
import tempfile

from toolchain import verification_environment
from verify import ROOT, VerificationError

# An init script observes the actual configured projects, including substituted builds.
# Assertions run after evaluation, before any task can invoke a deferred runtime.
PROFILE_ASSERTIONS = r'''
gradle.beforeProject { p ->
    p.afterEvaluate {
        assert p.providers.gradleProperty('verificationTargets').get() == 'android'
        assert !p.plugins.hasPlugin('org.jetbrains.kotlin.js')
        assert !p.plugins.hasPlugin('org.jetbrains.kotlin.js.nodejs')
        assert !p.plugins.hasPlugin('org.jetbrains.kotlin.js.yarn')
        assert !p.gradle.includedBuilds.any { it.name == 'webApp' }
        if (p.name == 'shared') {
            assert p.extensions.getByName('kotlin').targets.collect { it.name }.toSet() == ['metadata', 'android'].toSet()
            assert !p.extensions.getByName('kotlin').sourceSets.any { it.name.startsWith('js') || it.name.startsWith('ios') }
            assert !p.configurations.any { it.name.startsWith('js') || it.name.startsWith('ios') }
        }
        p.tasks.register('verifyAndroidProfile') {
            doLast { println("ANDROID_PROFILE ${p.name} targets=android") }
        }
    }
}
'''


def check_profile_output(text: str, modules: tuple[str, ...]) -> None:
    for module in modules:
        if f"ANDROID_PROFILE {module} targets=android" not in text:
            raise VerificationError(f"Missing Android profile assertion for {module}")


def configuration_android() -> None:
    env = verification_environment()
    with tempfile.TemporaryDirectory(prefix="climate-android-profile-") as temporary:
        output = Path(temporary).resolve()
        init = output / "profile.gradle"
        init.write_text(PROFILE_ASSERTIONS)
        entries = [
            ("shared", ("shared",), ["verifyAndroidProfile"]),
            ("androidApp", ("androidApp", "shared"), ["verifyAndroidProfile", ":shared:verifyAndroidProfile"]),
            (".", ("ClimateData", "shared", "androidApp"), ["verifyAndroidProfile", ":shared:verifyAndroidProfile", ":androidApp:verifyAndroidProfile"]),
        ]
        for index, (entry, modules, tasks) in enumerate(entries):
            # Distinct output/cache for each entry point. No --write-locks, runtime
            # installation, Node/browser/Native task, or source mutation.
            result = subprocess.run(
                [str(ROOT / "gradlew"), "--project-cache-dir", str(output / f"cache-{index}"),
                 f"-PverificationOutputRoot={output / f'build-{index}'}", "-PverificationTargets=android",
                 "--no-configuration-cache", "--console=plain", "--rerun-tasks", "-I", str(init), *tasks],
                cwd=ROOT / entry, env=env, capture_output=True, text=True, timeout=180,
            )
            if result.returncode:
                raise VerificationError(f"Android configuration failed ({entry}):\n{result.stdout}\n{result.stderr}")
            check_profile_output(result.stdout, modules)
            print(f"Android profile configured: {entry}; {', '.join(modules)}", flush=True)
