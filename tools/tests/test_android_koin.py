from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

from android_koin import required_devices, check_reports, CLASSES
from architecture import violations
from verify import ROOT, VerificationError


class AndroidKoinProofTests(unittest.TestCase):
    def test_required_devices_selects_both_apis_and_ignores_api37(self):
        replies = ["List of devices attached\na\tdevice\nb\tdevice\nc\tdevice\n", "37\n", "26\n", "36\n"]
        with patch("android_koin.subprocess.run", side_effect=[subprocess.CompletedProcess([], 0, stdout=x) for x in replies]):
            self.assertEqual(["b", "c"], required_devices({"ANDROID_HOME": "/sdk"}))

    def test_missing_runtime_and_sdk_fail(self):
        with self.assertRaises(VerificationError):
            required_devices({})
        with patch("android_koin.subprocess.run", return_value=subprocess.CompletedProcess([], 0, stdout="List of devices attached\n")):
            with self.assertRaises(VerificationError):
                required_devices({"ANDROID_HOME": "/sdk"})

    def test_both_targeted_reports_are_required_without_skips(self):
        with tempfile.TemporaryDirectory() as temporary:
            path = Path(temporary) / "report.xml"
            cases = ''.join(f'<testcase classname="{name}"/>' for name in CLASSES)
            path.write_text(f'<testsuite>{cases}</testsuite>')
            self.assertEqual(2, check_reports([path]))
            for xml in ('<testsuite/>', '<testsuite><testcase classname="HomeViewModelTest"/></testsuite>', f'<testsuite>{cases}<testcase classname="other"><skipped/></testcase></testsuite>'):
                path.write_text(xml)
                with self.assertRaises(VerificationError):
                    check_reports([path])

    def test_koin_and_android_mvi_negative_shared_fixtures(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            file = root / "shared/src/commonMain/kotlin/com/climatedata/bootstrap/Fixture.kt"
            file.parent.mkdir(parents=True)
            for code in ('import org.koin.dsl.module', 'class HomeIntent', 'class ClimateUiState', 'object HomeReducer', 'import androidx.lifecycle.ViewModel'):
                file.write_text('package com.climatedata.bootstrap\n' + code)
                self.assertTrue(violations(root), code)
            file.write_text('package com.climatedata.domain.model\ndata class WeatherCell(val value: Double)')
            self.assertEqual([], violations(root))

    def test_viewmodel_koin_service_locator_is_rejected(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            shared = root / "shared/src/commonMain/Fixture.kt"
            shared.parent.mkdir(parents=True)
            shared.write_text('package com.climatedata.domain.model\nclass Weather')
            vm = root / "androidApp/src/main/HomeViewModel.kt"
            vm.parent.mkdir(parents=True)
            vm.write_text('package com.climatedata.android.presentation\nimport org.koin.core.component.KoinComponent\nclass HomeViewModel : KoinComponent')
            self.assertTrue(violations(root))

    def test_android_wiring_and_pinned_catalog(self):
        import tomllib
        catalog = tomllib.loads((ROOT / 'gradle/libs.versions.toml').read_text())
        self.assertEqual('4.1.1', catalog['versions']['koin'])
        vm = (ROOT / 'androidApp/src/main/kotlin/com/climatedata/android/presentation/HomeViewModel.kt').read_text()
        self.assertIn('private val getAppInfo: GetAppInfo', vm)
        self.assertNotIn('org.koin', vm)
        self.assertIn('asStateFlow()', vm)
        manifest = (ROOT / 'androidApp/src/main/AndroidManifest.xml').read_text()
        self.assertIn('android:name=".ClimateApplication"', manifest)
        module = (ROOT / 'androidApp/src/main/kotlin/com/climatedata/android/di/AndroidModule.kt').read_text()
        self.assertIn('fun androidModule(graphFactory: () -> AppGraph', module)
        self.assertIn('single { graphFactory() } onClose { it?.close() }', module)
        self.assertIn('AndroidAppGraph.create()', module)
