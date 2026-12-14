import unittest
from xml.sax.saxutils import quoteattr

from android_smoke import EXPECTED, PACKAGE, assert_sentinel, smoke
from unittest.mock import patch
from verify import VerificationError


def hierarchy(texts=EXPECTED, package=PACKAGE):
    return '<?xml version="1.0"?><hierarchy>' + ''.join(
        f'<node package={quoteattr(package)} text={quoteattr(text)}/>' for text in texts
    ) + '</hierarchy>\nUI hierarchy dumped to: /dev/tty'


class AndroidSmokeTests(unittest.TestCase):
    def test_real_ui_hierarchy_with_sentinel_passes(self):
        assert_sentinel(hierarchy())

    def test_missing_or_changed_sentinel_fails(self):
        for texts in (set(), {"ClimateData"}, {"ClimateData", "wrong summary"}):
            with self.subTest(texts=texts), self.assertRaises(VerificationError):
                assert_sentinel(hierarchy(texts))

    def test_text_from_other_app_does_not_count(self):
        with self.assertRaises(VerificationError):
            assert_sentinel(hierarchy(package="another.app"))

    def test_missing_report_and_unsafe_xml_fail(self):
        for output in ("", "ERROR: null root node", hierarchy().replace('<hierarchy>', '<!DOCTYPE hierarchy><hierarchy>')):
            with self.subTest(output=output), self.assertRaises(VerificationError):
                assert_sentinel(output)

    def test_unapproved_android_api_fails_before_build(self):
        with patch("android_smoke.verification_environment", return_value={"ANDROID_HOME": "/sdk"}), patch("android_smoke.subprocess.run") as run:
            run.return_value.stdout = "37\n"
            with self.assertRaises(VerificationError):
                smoke(["emulator-test"])
            self.assertEqual(1, run.call_count)

    def test_empty_device_list_fails(self):
        with self.assertRaises(VerificationError):
            smoke([])

    def test_oversized_and_null_xml_fail(self):
        for output in ("x" * 10_000_001, hierarchy() + chr(0)):
            with self.assertRaises(VerificationError):
                assert_sentinel(output)

    def test_missing_sdk_fails(self):
        with patch("android_smoke.verification_environment", return_value={}):
            with self.assertRaises(VerificationError):
                smoke(["emulator-test"])
