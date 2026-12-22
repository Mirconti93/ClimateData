import hashlib
import json
from pathlib import Path
import sys
import tempfile
import tomllib
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from architecture import violations
from verify import read_xml

ROOT = Path(__file__).resolve().parents[2]
BASE = "shared/src/commonMain/kotlin/com/climatedata/"


class ArchitectureTests(unittest.TestCase):
    def test_repository_has_no_boundary_violations(self):
        self.assertEqual([], violations(ROOT))

    def test_all_logical_packages_exist(self):
        for package in ("domain/model", "domain/repository", "domain/usecase", "data/remote", "data/mapper", "data/repository", "bootstrap"):
            with self.subTest(package=package):
                files = list((ROOT / BASE / package).glob("*.kt"))
                self.assertTrue(files, package)
                self.assertIn("package com.climatedata." + package.replace("/", "."), files[0].read_text())

    def test_gradle_modules_and_platform_targets(self):
        settings = (ROOT / "settings.gradle.kts").read_text()
        for name in ("shared", "androidApp", "webApp"):
            self.assertIn(f'includeBuild("{name}")', settings)
            local_settings = (ROOT / name / "settings.gradle.kts").read_text()
            self.assertIn(f'rootProject.name = "{name}"', local_settings)
            self.assertIn('../gradle/libs.versions.toml', local_settings)
            self.assertEqual((ROOT / "gradle.properties").read_text(),
                             (ROOT / name / "gradle.properties").read_text())
        shared_settings = (ROOT / "shared/settings.gradle.kts").read_text()
        self.assertNotIn("includeBuild", shared_settings)
        shared = (ROOT / "shared/build.gradle.kts").read_text()
        for target in ("android {", "iosArm64", "iosSimulatorArm64", "js {",  'baseName = "ClimateShared"', "isStatic = true"):
            self.assertIn(target, shared)
        for app in ("androidApp", "webApp"):
            code = (ROOT / app / "build.gradle.kts").read_text()
            self.assertIn('"com.climatedata:shared:0.1.0"', code)
            self.assertNotIn('project(":shared")', code)
            self.assertIn('includeBuild("../shared")', (ROOT / app / "settings.gradle.kts").read_text())
        self.assertIn("libs.plugins.compose.compiler", (ROOT / "androidApp/build.gradle.kts").read_text())
        self.assertNotIn("compose.compiler", shared)
        self.assertIn("libs.dom", (ROOT / "webApp/build.gradle.kts").read_text())

    def test_android_migration_uses_supported_plugins_and_host_tests(self):
        catalog = tomllib.loads((ROOT / "gradle/libs.versions.toml").read_text())
        self.assertEqual("com.android.kotlin.multiplatform.library", catalog["plugins"]["android-library"]["id"])
        shared = (ROOT / "shared/build.gradle.kts").read_text()
        app = (ROOT / "androidApp/build.gradle.kts").read_text()
        self.assertIn("withHostTestBuilder", shared)
        self.assertNotIn("androidTarget", shared)
        self.assertNotIn("libs.plugins.kotlin.android", app)
        self.assertIn('testImplementation(kotlin("test-junit"))', app)
        self.assertIn('orElse("all")', shared)
        self.assertIn('verificationTargets == "all"', shared)
        for code in (shared, app):
            self.assertIn('buildToolsVersion = "36.0.0"', code)
            self.assertIn("JvmTarget.JVM_17", code)
            self.assertNotIn("kotlinOptions", code)

    def test_pinned_versions_and_wrapper_integrity(self):
        catalog = tomllib.loads((ROOT / "gradle/libs.versions.toml").read_text())
        expected = {"kotlin": "2.4.21", "agp": "9.1.0", "ktor": "3.3.1", "coroutines": "1.10.2", "serialization": "1.9.0", "datetime": "0.7.1", "compose-bom": "2025.10.01", "activity": "1.11.0", "lifecycle": "2.9.4", "koin": "4.1.1"}
        self.assertEqual(expected, catalog["versions"])
        jar = ROOT / "gradle/wrapper/gradle-wrapper.jar"
        self.assertEqual("81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f", hashlib.sha256(jar.read_bytes()).hexdigest())
        props = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text()
        self.assertIn("gradle-9.5.1-bin.zip", props)
        self.assertIn("bafc141b619ad6350fd975fc903156dd5c151998cc8b058e8c1044ab5f7b031f", props)
        self.assertTrue((ROOT / "gradlew").stat().st_mode & 0o111)

    def test_resolved_lockfiles_are_present_and_portable(self):
        for module in ("shared", "androidApp", "webApp"):
            with self.subTest(module=module):
                content = (ROOT / module / "gradle.lockfile").read_text()
                self.assertIn("org.jetbrains.kotlin:kotlin-stdlib:2.4.21=", content)
                self.assertNotIn(str(ROOT), content)
        for module in ("shared", "webApp"):
            content = (ROOT / module / "kotlin-js-store/package-lock.json").read_text()
            lock = json.loads(content)
            self.assertEqual(3, lock["lockfileVersion"])
            self.assertGreater(len(lock["packages"]), 1)
            self.assertNotIn(str(ROOT), content)
            self.assertNotIn("/tmp/climatedata", content)

    def test_build_configuration_supports_external_output(self):
        code = (ROOT / "gradle/module-conventions.gradle.kts").read_text()
        self.assertIn('gradleProperty("verificationOutputRoot")', code)
        self.assertIn("canonicalFile", code)
        self.assertIn("layout.buildDirectory.set", code)
        self.assertIn("lockAllConfigurations()", code)
        for module in ("shared", "androidApp", "webApp"):
            build = (ROOT / module / "build.gradle.kts").read_text()
            self.assertIn('apply(from = "../gradle/module-conventions.gradle.kts")', build)
            if module != "androidApp":
                self.assertIn('version.set("22.14.0")', build)

    def test_xcode_project_and_deployment_configuration(self):
        project = (ROOT / "iosApp/ClimateData.xcodeproj/project.pbxproj").read_text()
        self.assertIn("PBXNativeTarget", project)
        self.assertIn("com.apple.product-type.application", project)
        config = (ROOT / "iosApp/Configuration/Config.xcconfig").read_text()
        self.assertIn("IPHONEOS_DEPLOYMENT_TARGET = 16.0", config)
        scheme = read_xml(ROOT / "iosApp/ClimateData.xcodeproj/xcshareddata/xcschemes/ClimateData.xcscheme")
        self.assertEqual("Scheme", scheme.tag)

    def test_negative_boundary_mutations_are_rejected(self):
        cases = [
            ("domain/model/Bad.kt", "package com.climatedata.domain.model\nimport io.ktor.client.HttpClient\n"),
            ("domain/model/Bad.kt", "package com.climatedata.domain.model\nimport com.climatedata.data.remote.*\n"),
            ("domain/model/Bad.kt", "package com.climatedata.domain.model\nval client = io.ktor.client.HttpClient()\n"),
            ("domain/model/Bad.kt", "package com.climatedata.domain.model\nimport androidx.compose.runtime.Composable as Render\n"),
            ("data/remote/Bad.kt", "package com.climatedata.data.remote\nimport org.w3c.dom.Element\n"),
            ("data/remote/Bad.kt", "package com.climatedata.data.remote\ndata class PublicDto(val value: Int)\n"),
            ("data/remote/Bad.kt", "package com.climatedata.data.remote\npublic fun leak() = 0\n"),
            ("domain/model/Bad.kt", "package com.climatedata.data.remote\ninternal object WrongPackage\n"),
        ]
        for relative, content in cases:
            with self.subTest(relative=relative, content=content), tempfile.TemporaryDirectory() as tmp:
                root = Path(tmp)
                source = root / BASE / relative
                source.parent.mkdir(parents=True)
                source.write_text(content)
                self.assertTrue(violations(root), content)

    def test_internal_data_and_comments_are_accepted(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            source = root / BASE / "data/remote/Good.kt"
            source.parent.mkdir(parents=True)
            source.write_text('package com.climatedata.data.remote\n// import SwiftUI\ninternal data class Dto(val text: String = "UIKit")\n')
            self.assertEqual([], violations(root))

    def test_multiline_internal_dto_parameters_are_not_top_level_leaks(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            path = root / BASE / 'data/remote/Dto.kt'
            path.parent.mkdir(parents=True)
            dto = 'package com.climatedata.data.remote\n@Serializable\ninternal data class Dto(\n val name: String,\n val latitude: Double,\n)\n'
            path.write_text(dto)
            self.assertEqual([], violations(root))
            for leak in ('val leaked = 1', 'public fun leaked() = 0', 'class PublicDto(\n val name: String,\n)'):
                path.write_text(dto + leak)
                self.assertTrue(violations(root), leak)
            path.write_text(dto.replace('internal data class', 'data class'))
            self.assertTrue(violations(root))

    def test_presentation_cannot_import_internal_data(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "shared/src/commonMain").mkdir(parents=True)
            (root / "shared/src/commonMain/Base.kt").write_text("package com.climatedata.domain\n")
            (root / "webApp").mkdir()
            (root / "webApp/Bad.kt").write_text("import com.climatedata.data.remote.Client\n")
            self.assertTrue(violations(root))
