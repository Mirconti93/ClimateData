"""Android query gate: targeted MVI tests plus real Compose interactions on API 26/36."""
from bootstrap import instrumented_android, RUNNER

CASES = {'searchSelectionAndValidation', 'blankEmptyAndNetworkMessages', 'invalidFieldsAndTimeZoneMessages', 'obsoleteSearchDoesNotReplaceResults'}


def android_query() -> None:
    instrumented_android(test_pattern='test_android_query.py', shared_class=None,
                         host_class='android.presentation.AndroidQueryFlowTest', runner=RUNNER, cases=CASES, prefix='query', instrumentation_args=('-e', 'suite', 'query'))
