import unittest
from unittest.mock import patch
from android_home import android_home, CASES, RUNNER
from bootstrap import check_instrumentation
from android_smoke import information_button_center, PACKAGE
from verify import ROOT, VerificationError


class HomeRunnerTests(unittest.TestCase):
    def test_gate_requires_real_activity_suite_and_both_devices(self):
        with patch('android_home.instrumented_android') as run:
            android_home()
        run.assert_called_once_with(test_pattern='test_android_home.py', shared_class=None,
                                    host_class='android.presentation.HomeMviTest', runner=RUNNER,
                                    cases=CASES, prefix='home', instrumentation_args=('-e', 'suite', 'home'))

    def test_home_protocol_rejects_missing_or_failed_cases(self):
        text = '\n'.join(f'INSTRUMENTATION_STATUS: home_pass={case}' for case in sorted(CASES)) + '\nINSTRUMENTATION_RESULT: home_tests=3\nINSTRUMENTATION_CODE: -1'
        check_instrumentation(text, CASES, 'home')
        for bad in ('', text.replace('home_tests=3', 'home_tests=0'), text.replace('CODE: -1', 'CODE: 0'), text + '\nhome_failure=broken'):
            with self.assertRaises(VerificationError):
                check_instrumentation(bad, CASES, 'home')

    def test_smoke_navigates_to_information_without_weakening_sentinel(self):
        xml = f'<?xml version="1.0"?><hierarchy><node package="{PACKAGE}" resource-id="home_information" clickable="true" bounds="[10,20][110,60]"/></hierarchy>'
        self.assertEqual((60, 40), information_button_center(xml))
        for bad in (xml.replace(PACKAGE, 'other.app'), xml.replace('clickable="true"', 'clickable="false"'), xml.replace('[10,20][110,60]', ''), xml.replace('home_information', 'other')):
            with self.assertRaises(VerificationError):
                information_button_center(bad)

    def test_home_proof_never_replaces_activity_content_or_overrides_live_koin(self):
        test = (ROOT / 'androidApp/src/androidTest/kotlin/com/climatedata/android/home/AndroidHomeFlowTest.kt').read_text()
        self.assertNotIn('.setContent', test)
        self.assertNotIn('onIntent(', test)
        graph = (ROOT / 'androidApp/src/androidTest/kotlin/com/climatedata/android/home/HomeTestGraph.kt').read_text()
        self.assertNotIn('loadKoinModules', graph)
        self.assertIn('MockEngine', graph)
        activity = (ROOT / 'androidApp/src/main/kotlin/com/climatedata/android/MainActivity.kt').read_text()
        self.assertIn('var infoVisible by rememberSaveable { mutableStateOf(false) }', activity)
        self.assertIn('BackHandler(enabled = infoVisible)', activity)
