"""Compact rows and 20-series chevron pages on the actual Android home."""
from bootstrap import instrumented_android, RUNNER

CASES = {'datesValuesAndHeading', 'paginationWithChevrons', 'crossYearAndLeapDay'}


def android_compact_results():
    instrumented_android(test_pattern='test_android_compact_results.py', shared_class=None,
                         host_class='android.presentation.AndroidCompactResultsTest', runner=RUNNER,
                         cases=CASES, prefix='compact', instrumentation_args=('-e', 'suite', 'compact'),
                         instrumentation_timeout=600)
