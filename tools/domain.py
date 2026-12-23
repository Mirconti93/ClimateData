"""Targeted shared domain/data proofs; Native runtime recovery remains deferred."""
from pathlib import Path
import subprocess
import tempfile
import time
import unittest

from toolchain import verification_environment
from verify import ROOT, VerificationError, check_junit, read_xml, run_tests


def check_targeted_reports(paths: list[Path], test_class: str) -> int:
    count = check_junit(paths)
    cases = [case for path in paths for case in read_xml(path).iter("testcase")]
    if any(case.find("skipped") is not None for case in cases):
        raise VerificationError("Targeted domain tests must not be skipped")
    if not cases or any(test_class not in case.get("classname", "") for case in cases):
        raise VerificationError(f"Expected only executed {test_class} tests")
    return count


# Minimum original fixture counts; additions are allowed, missing cases are not.
ANDROID_FIXTURES = {
    "android.presentation.AndroidCompactResultsTest": (6, {"pageBoundariesCoverEveryElementOnce", "invalidPageOffsetsAreRejected", "compactRowsShowOnlyDateAndBareValue", "referenceIndicatorAndLocalizedNumberRemainSeparate", "crossYearUsesActualDayNotSeriesStartingYear", "missingLeapDayRemainsExplicitlyNominal"}),
    "android.presentation.AndroidMetricStateTest": (8, {"defaultsIncludeRequiredMetricsEvenBeforeOrWithoutData", "discoversMetricsFromEveryYearIncludingNullAndLateValues", "selectingMetricDoesNotCallRepositoriesOrChangeQueryPositionOrPage", "rejectsIdsOutsideCurrentCatalogWithoutChangingState", "validNewQueryResetsCatalogAndSelectionButInvalidSubmitDoesNot", "navigationAndRetryKeepSelectionCatalogAndSubmittedParameters", "obsoleteCompletionsCannotContaminateNewQueryCatalog", "unionIsStableDeduplicatedAndIndependentOfInputLists"}),
    "android.presentation.HomeMviTest": (3, {"reducerIsPureAndDoesNotChangePreviousState", "initialIntentLoadsOnceWithoutKoinAndRepeatedIntentIsIdempotent", "stateIsReadOnlyAndEmitsInitializedValueToACollector"}),
    "android.presentation.QueryDateRangeTest": (6, {"calendarDaysUseUtcRegardlessOfDeviceZone", "calendarCoversEntireDomainYearRange", "singleDayRangeAndUnsentResultsRemainIndependent", "invalidCalendarInputsAreNotNormalized", "selectingRangePreservesAllNonDateDraftFields", "rangeSelectionUpdatesBothDatesAndClearsOnlyDateErrors"}),
    "DailyMetricArchiveTest": (5, {"parsedAdditionalValuesReachSnapshotDayThroughRealRepository", "preservesAdditionalNumbersUnitsAndMetadataExclusion", "preservesTextCodesTimeAndUnknownFormatsWithoutInventedValues", "nullOnlyAndEmptyDateSeriesKeepTheirDescriptors", "rejectsMalformedAdditionalLengthsUnitsAndNonFiniteValues"}),
    "DailyMetricSnapshotTest": (5, {"delayedAdditionalMetricSurvivesAllDayAndYearProjections", "conflictingUnitsOrKindsFailOnlyTheConflictingWindow", "missingDescriptorTypeCanBeRefinedWithoutLosingNullSeries", "retryPreservesCatalogPartialValuesAndOriginalSnapshots", "freezesDescriptorListsAndKeepsCatalogWithNoDays"}),
    "DailyMetricModelTest": (7, {"additionalMetricIsNotLimitedToKnownCatalog", "knownAccessorsAndCopyUseOneCanonicalValue", "missingZeroUnknownAndUninterpretableAreIndependent", "supportsTextCodeAndLocalDateTimeWithoutZoneInference", "rejectsDuplicateAndShadowedMetricIds", "rejectsInvalidDescriptorsTypesAndNonFiniteNumbers", "collectionsOwnDefensiveCopiesAndHaveValueEquality"}),
    "android.presentation.AndroidComparisonFlowTest": (11, {"submitPublishesProgressAndKeepsResultsBoundToOriginalQuery", "partialRetryUsesOriginalQueryAndOnlyFailedWindows", "newSubmitAndReducerRejectOldCompletionsIncludingCancelledRequests", "additionalMetricsRenderTypedValuesUnitsAndExplicitMissingStates", "selectedMetricRowsNeverContainOtherMeasurements"}),
    "android.presentation.AndroidQueryFlowTest": (10, {"homonymsRequireExplicitSelectionAndKeepContextAndCoordinates", "allInvalidQueryInputsUseSharedValidationWithFieldMessages", "nonCooperativeOldSearchCannotReplaceNewResults"}),
    "BootstrapTest": (6, {"resolvesPublicUseCasesAndKeepsLocalSentinel", "closeIsIdempotentAndRejectsFutureNetworkCalls", "cancellingOneConsumerDoesNotCloseClientOrInterruptAnother"}),
    "android.bootstrap.AndroidBootstrapTest": (2, {"koinResolvesSharedCasesAndClosesGraphExactlyAtContainerBoundary", "clearingViewModelCancelsOnlyItsConsumerAndPreservesApplicationClient"}),
    "ComparisonExecutionTest": (15, {"initialProgressAndFinalSnapshotsAreIndependentValues", "retryKeepsOriginalQueryAndDoesNotReloadSuccessfulWindows", "cancellationExceptionsAndCallerTimeoutAreNeverConvertedToWindowErrors"}),
    "RetrievalPolicyTest": (18, {"schedulerLimitsTwoInFlightAndSpacesEveryStart", "retryAfterExtendsAlreadyWaitingArchiveWithoutAutomaticRetry", "pre1940RetainsEverySeriesAndMakesZeroHttpCalls"}),
    "ArchiveContractTest": (15, {"exactEra5RequestUsesSelectedCoordinatesFullDatesAndDailyVariables", "zeroNullUnknownAndProviderMeanRemainDistinct", "provenancePreservesRequestedAndGridCoordinatesAndInjectedClock"}),
    "GeocodingContractTest": (13, {"exactEncodedRequestPreservesSpecialCharacters", "homonymsPreserveOrderContextAndSelectedCoordinates", "blankInputNeverCallsRepositoryOrHttp"}),
    "QueryValidationTest": (17, {"noSelectedLocationPreventsWeatherRequests", "todayIsComputedInSelectedLocationNotDeviceTimeZone", "correctedSubmissionIsValidAndReferenceDoesNotShiftWithClock"}),
    "ComparisonPlanTest": (15, {"legnanoAugustTwentyYearsProducesTwentyOneThirtyDaySeries", "onlyFebruary29HasEmptyNonLeapHistoricalSeries", "veryLargePlansAllowSmallPagesWithoutBuildingTheCartesianProduct"}),
    "WeatherSemanticsTest": (13, {"everyDocumentedWmoCodeHasItsOwnSemanticCondition", "missingCodeAndClearSkyAreDifferent", "era5ProvenancePreservesGridAndRequestedCoordinatesSeparately"}),
}


def check_android_reports(paths: list[Path], test_class: str, directory: Path, started_ns: int) -> int:
    for path in paths:
        if not path.resolve().is_relative_to(directory.resolve()) or path.stat().st_mtime_ns < started_ns:
            raise VerificationError(f"Stale or external domain report: {path}")
    count = check_targeted_reports(paths, test_class)
    cases = [case for path in paths for case in read_xml(path).iter("testcase")]
    if {case.get("classname") for case in cases} != {f"com.climatedata.{test_class}"}:
        raise VerificationError(f"Expected exact Android-host class: {test_class}")
    # KMP host reports may append a target suffix to the method name.
    names = {case.get("name", "").split("[", 1)[0].strip().removesuffix("()") for case in cases}
    minimum, expected = ANDROID_FIXTURES[test_class]
    if count < minimum or len(names) != count or not expected.issubset(names):
        raise VerificationError(f"Missing or duplicated {test_class} cases: executed={count}, expected>={minimum}, missing={sorted(expected - names)}")
    return count


def targeted_android(test_class: str, label: str) -> None:
    from android_profile import PROFILE_ASSERTIONS, check_profile_output
    loader = unittest.TestLoader()
    tests = loader.discover(str(ROOT / "tools/tests"), pattern="test_domain_android.py")
    if tests.countTestCases() == 0:
        raise VerificationError("Missing Android-host runner tests")
    run_tests(tests)
    env = verification_environment()
    with tempfile.TemporaryDirectory(prefix=f"climate-domain-{label}-android-") as temporary:
        output = Path(temporary).resolve()
        init = output / "profile.gradle"
        init.write_text(PROFILE_ASSERTIONS)
        reports = output / "build/shared/test-results/testAndroidHostTest"
        if reports.exists():
            raise VerificationError("Domain reports must start from a fresh directory")
        started_ns = time.time_ns()
        result = subprocess.run([
            str(ROOT / "gradlew"), "--project-cache-dir", str(output / "cache"),
            f"-PverificationOutputRoot={output / 'build'}", "-PverificationTargets=android",
            "--no-configuration-cache", "--console=plain", "--rerun-tasks", "-I", str(init),
            "verifyAndroidProfile", "verifyToolchain", "testAndroidHostTest", "--tests", f"com.climatedata.{test_class}",
        ], cwd=ROOT / "shared", env=env, capture_output=True, text=True, timeout=600)
        if result.returncode:
            raise VerificationError(f"Android-host domain build failed:\n{result.stdout}\n{result.stderr}")
        check_profile_output(result.stdout, ("shared",))
        count = check_android_reports(list(reports.glob("*.xml")), test_class, reports, started_ns)
        print(f"Android-host/JVM: {count} executed {test_class} tests; JS/Native and UI not certified", flush=True)


def data_metrics_android() -> None:
    tests = unittest.TestLoader().discover(str(ROOT / "tools/tests"), pattern="test_domain_metrics.py")
    if tests.countTestCases() == 0:
        raise VerificationError("Missing metric runner tests")
    run_tests(tests)
    for test_class, label in (("DailyMetricArchiveTest", "data-metrics"), ("DailyMetricSnapshotTest", "snapshot-metrics"), ("ArchiveContractTest", "archive-regression"), ("ComparisonExecutionTest", "comparison-regression")):
        targeted_android(test_class, label)


def metrics_android() -> None:
    tests = unittest.TestLoader().discover(str(ROOT / "tools/tests"), pattern="test_domain_metrics.py")
    if tests.countTestCases() == 0:
        raise VerificationError("Missing metric runner tests")
    run_tests(tests)
    targeted_android("DailyMetricModelTest", "metrics")
    targeted_android("WeatherSemanticsTest", "metrics-regression")


def comparison_android() -> None:
    targeted_android("ComparisonExecutionTest", "comparison")


def policy_android() -> None:
    targeted_android("RetrievalPolicyTest", "policy")


def archive_android() -> None:
    targeted_android("ArchiveContractTest", "archive")


def geocoding_android() -> None:
    targeted_android("GeocodingContractTest", "geocoding")


def validation_android() -> None:
    targeted_android("QueryValidationTest", "validation")


def calendar_android() -> None:
    targeted_android("ComparisonPlanTest", "calendar")


def weather_android() -> None:
    targeted_android("WeatherSemanticsTest", "weather")


def validation_android_web() -> None:
    targeted_android_web("QueryValidationTest", "validation")


def calendar_android_web() -> None:
    targeted_android_web("ComparisonPlanTest", "calendar")


def weather_android_web() -> None:
    targeted_android_web("WeatherSemanticsTest", "weather")


def targeted_android_web(test_class: str, label: str) -> None:
    env = verification_environment()
    with tempfile.TemporaryDirectory(prefix=f"climate-domain-{label}-") as temporary:
        output = Path(temporary).resolve()
        print(f"SCOPE domain {label} Android/JVM and JS browser only; Native pending gate 9.1", flush=True)
        for task in ("testAndroidHostTest", "jsBrowserTest"):
            subprocess.run([
                str(ROOT / "gradlew"), "--project-cache-dir", str(output / "cache"),
                f"-PverificationOutputRoot={output / 'build'}", "-PverificationTargets=android-web",
                "--console=plain", "--rerun-tasks", "verifyToolchain", task,
                "--tests", f"com.climatedata.{test_class}",
            ], cwd=ROOT / "shared", env=env, check=True, timeout=600)
            count = check_targeted_reports(
                list((output / "build/shared/test-results" / task).glob("*.xml")), test_class)
            print(f"{task}: {count} executed {test_class} tests", flush=True)
