"""Exercise the offline inspector with a minimal BetterP2P mod directory."""
import hashlib
import json
import runpy
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from zipfile import ZipFile


ROOT = next(p for p in Path(__file__).resolve().parents if (p / 'test-tools/matrix').is_dir())
MATRIX = ROOT / 'test-tools/matrix'
sys.path.insert(0, str(MATRIX))
SCANNER = runpy.run_path(str(MATRIX / 'gap-scanner.py'))
TARGET = 'com/projecturanus/betterp2p/client/gui/Filter$5'
ARCHIVE = 'betterp2p-1.12.2-1.2.3-extended_life.jar'


class BetterP2PMatrixTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.cp = SCANNER['classpath']()

    def test_only_registered_variant_skips_missing_target(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            mods = root / 'mods'
            mods.mkdir()
            source = root / 'GuiAdvancedMemoryCard.java'
            source.write_text('package com.projecturanus.enhancedp2p.client.gui; public class GuiAdvancedMemoryCard {}')
            subprocess.run([SCANNER['jdk']('javac'), '-d', str(root), str(source)], check=True)
            marker = 'com/projecturanus/enhancedp2p/client/gui/GuiAdvancedMemoryCard.class'
            gaps = json.loads((MATRIX / 'known-gaps.json').read_text())
            # Register the fixture digest in a temporary copy of the production rule.
            def register_fixture(jar):
                return {**gaps, TARGET: {**gaps[TARGET], 'sha256': hashlib.sha256(jar.read_bytes()).hexdigest()}}

            cases = [
                ('dj2', ARCHIVE, True, register_fixture, True),
                ('dj2', ARCHIVE, False, register_fixture, False),
                ('dj2', 'unknown.jar', True, register_fixture, False),
                ('nomiceu', ARCHIVE, True, register_fixture, False),
                ('dj2', ARCHIVE, True, lambda jar: gaps, False),
                ('dj2', ARCHIVE, True, lambda jar: {}, False),
            ]
            for slot, filename, include_marker, rules, accepted in cases:
                with self.subTest(slot=slot, filename=filename, marker=include_marker, rules=rules):
                    jar = mods / filename
                    with ZipFile(jar, 'w') as archive:
                        archive.writestr('mcmod.info', '[{"modid":"betterp2p"}]')
                        if include_marker:
                            archive.write(root / marker, marker)
                    registry = root / 'gaps.json'
                    registry.write_text(json.dumps(rules(jar)))
                    scan = subprocess.run([SCANNER['jdk']('java'), '-cp', self.cp, 'MatrixInspector',
                                           str(SCANNER['PRODUCT']), str(mods), str(MATRIX / 'slots.json'),
                                           slot, str(registry)], capture_output=True, text=True)
                    self.assertEqual(accepted, 'KNOWN_ACCEPTED ' + TARGET + ' ' in scan.stdout, scan.stderr)
                    self.assertEqual(not accepted, 'target class missing ' + TARGET in scan.stdout, scan.stderr)
                    jar.unlink()


if __name__ == '__main__':
    unittest.main()
