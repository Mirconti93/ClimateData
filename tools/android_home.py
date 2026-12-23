"""Production Activity home route with process-isolated fake networking and API 26/36 proof."""
from bootstrap import instrumented_android, RUNNER

CASES = {'initialHomeValidationAndSystemBack', 'informationReturnPreservesDraftAndResults', 'rotationPreservesInformationRouteAndQuery'}


def android_home():
    instrumented_android(test_pattern='test_android_home.py', shared_class=None,
                         host_class='android.presentation.HomeMviTest', runner=RUNNER,
                         cases=CASES, prefix='home', instrumentation_args=('-e', 'suite', 'home'))
