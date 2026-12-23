import struct
import unittest
import xml.etree.ElementTree as ET
from verify import ROOT

ANDROID = '{http://schemas.android.com/apk/res/android}'
RES = ROOT / 'androidApp/src/main/res'


def xml(path):
    text = path.read_text()
    if '<!DOCTYPE' in text.upper() or '<!ENTITY' in text.upper():
        raise ValueError('Unsafe resource XML')
    return ET.fromstring(text)


class LauncherIconTests(unittest.TestCase):
    def test_manifest_uses_packaged_icon_for_standard_and_round_launchers(self):
        app = xml(ROOT / 'androidApp/src/main/AndroidManifest.xml').find('application')
        self.assertEqual('@mipmap/ic_launcher', app.get(ANDROID + 'icon'))
        self.assertEqual('@mipmap/ic_launcher', app.get(ANDROID + 'roundIcon'))

    def test_every_density_has_legacy_and_full_adaptive_layers(self):
        for density, legacy, layer in [('mdpi', 48, 108), ('hdpi', 72, 162), ('xhdpi', 96, 216), ('xxhdpi', 144, 324), ('xxxhdpi', 192, 432)]:
            for name in ('ic_launcher', 'ic_launcher_background', 'ic_launcher_foreground', 'ic_launcher_monochrome'):
                data = (RES / f'mipmap-{density}/{name}.png').read_bytes()
                self.assertEqual(b'\x89PNG\r\n\x1a\n', data[:8])
                size = legacy if name == 'ic_launcher' else layer
                self.assertEqual((size, size), struct.unpack('>II', data[16:24]))

    def test_monochrome_layer_is_only_selected_on_api_33_and_later(self):
        for version in (26, 33):
            root = xml(RES / f'mipmap-anydpi-v{version}/ic_launcher.xml')
            self.assertEqual('adaptive-icon', root.tag)
            expected = {'background', 'foreground'} | ({'monochrome'} if version == 33 else set())
            self.assertEqual(expected, {node.tag for node in root})
            for node in root:
                self.assertEqual(f'@mipmap/ic_launcher_{node.tag}', node.get(ANDROID + 'drawable'))
