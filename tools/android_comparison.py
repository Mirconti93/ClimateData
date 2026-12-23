"""Android comparison gate: MVI host and real Compose rendering/rotation on API 26/36."""
from bootstrap import instrumented_android, RUNNER

CASES = {'valuesPaginationAndAttributionsWithLargeText', 'partialRetryKeepsSubmittedQueryAndSuccessfulValues',
         'rotationPreservesViewModelGraphAndInFlightQuery', 'oldResponseCannotReplaceNewComparison',
         'coverageLeapDayAndPendingPublicationRemainExplicit'}


def android_comparison() -> None:
    instrumented_android(test_pattern='test_android_comparison.py', shared_class=None,
                         host_class='android.presentation.AndroidComparisonFlowTest', runner=RUNNER, cases=CASES,
                         prefix='comparison', instrumentation_args=('-e', 'suite', 'comparison'))
