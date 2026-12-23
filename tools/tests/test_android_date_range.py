import unittest
from unittest.mock import patch
from android_date_range import android_date_range, CASES, RUNNER
from bootstrap import check_instrumentation
from verify import VerificationError, ROOT


class DateRangeRunnerTests(unittest.TestCase):
    def test_gate_requires_native_calendar_host_class_and_both_devices(self):
        with patch('android_date_range.instrumented_android') as run:
            android_date_range()
        run.assert_called_once_with(test_pattern='test_android_date_range.py', shared_class=None,
                                    host_class='android.presentation.QueryDateRangeTest', runner=RUNNER,
                                    cases=CASES, prefix='dates', instrumentation_args=('-e', 'suite', 'dates'))

    def test_protocol_rejects_missing_or_failed_cases(self):
        text = '\n'.join(f'INSTRUMENTATION_STATUS: dates_pass={case}' for case in sorted(CASES)) + '\nINSTRUMENTATION_RESULT: dates_tests=4\nINSTRUMENTATION_CODE: -1'
        check_instrumentation(text, CASES, 'dates')
        for bad in ('', text.replace('dates_tests=4', 'dates_tests=0'), text.replace('CODE: -1', 'CODE: 0'), text + '\ndates_failure=broken'):
            with self.assertRaises(VerificationError):
                check_instrumentation(bad, CASES, 'dates')

    def test_picker_does_not_silently_limit_years_or_use_two_pickers(self):
        source = (ROOT / 'androidApp/src/main/kotlin/com/climatedata/android/presentation/QueryDateRangePicker.kt').read_text()
        self.assertIn('CALENDAR_YEARS = 1..9999', source)
        self.assertIn('yearRange = CALENDAR_YEARS', source)
        self.assertIn('DateRangePicker(state = picker', source)
        self.assertNotIn('DatePickerDialog(', source)
        self.assertIn('openerFocus.requestFocus()', source)
        self.assertIn('focusProperties { canFocus = true }', source)
        driver = (ROOT / 'androidApp/src/androidTest/kotlin/com/climatedata/android/query/PlatformUi.kt').read_text()
        self.assertIn('if (all.none { it.packageName?.toString() == instrumentation.targetContext.packageName })', driver)
        self.assertIn('if (root.packageName?.toString() != instrumentation.targetContext.packageName) return', driver)
        self.assertIn('rootInActiveWindow ?: return', driver)
        flow = (ROOT / 'androidApp/src/androidTest/kotlin/com/climatedata/android/dates/AndroidDateRangeFlowTest.kt').read_text()
        self.assertIn('it.isFocused', flow)
