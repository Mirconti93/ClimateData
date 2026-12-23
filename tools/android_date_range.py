"""Native range calendar: host tests and real API 26/36 accessibility interactions."""
from bootstrap import instrumented_android, RUNNER

CASES = {'confirmCancelBackAndReopen', 'singleDayLeapDayAndCrossYear', 'emptyDraftRotationAndLargeText', 'extremeYearsAreSelectable'}


def android_date_range():
    instrumented_android(test_pattern='test_android_date_range.py', shared_class=None,
                         host_class='android.presentation.QueryDateRangeTest', runner=RUNNER,
                         cases=CASES, prefix='dates', instrumentation_args=('-e', 'suite', 'dates'))
