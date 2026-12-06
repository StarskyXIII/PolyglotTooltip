import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch
from zipfile import ZipFile

import curseforge_release as release


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.targets = release.release_targets()
        self.commit = "a" * 40
        self.artifacts = self.root / "artifacts"
        self.bundle = self.root / "bundle"
        (self.root / "changelogs").mkdir()
        for suffix in ("", "-1.12.2"):
            (self.root / "changelogs" / f"2.2{suffix}.md").write_text(f"Notes for 2.2{suffix}.")
        self.enterContext(patch.object(release, "ROOT", self.root))
        self.enterContext(patch.dict("os.environ", GITHUB_STEP_SUMMARY=str(self.root / "summary")))
        for target, (minecraft, loader) in self.targets.items():
            directory = self.artifacts / f"polyglottooltip-{target}"
            directory.mkdir(parents=True)
            jar = directory / f"polyglottooltip-{target}-2.2.jar"
            with ZipFile(jar, "w") as archive:
                if target == release.LEGACY:
                    self.legacy_jar = jar
                    continue
                archive.writestr(release.ENTRY_CLASS, bytes.fromhex("cafebabe00000041"))
                if loader == "fabric":
                    archive.writestr("fabric.mod.json", json.dumps({
                        "id": release.MOD_ID, "version": "2.2", "environment": "client",
                        "depends": {"minecraft": minecraft, "fabricloader": "*", "java": ">=21", "fabric-api": "*"},
                    }))
                else:
                    archive.writestr(release.JAR_METADATA[loader], f"""
[[mods]]
modId = "polyglottooltip"
version = "2.2"
[[dependencies.polyglottooltip]]
modId = "{loader}"
versionRange = "[1,)"
[[dependencies.polyglottooltip]]
modId = "minecraft"
versionRange = "[{minecraft}]"
""")
        self.write_legacy()

    def write_legacy(self, *, major=52, entry=release.LEGACY_ENTRY_CLASS, **metadata):
        mod = dict(modid=release.MOD_ID, version="2.2", mcversion="1.12.2")
        mod.update(metadata)
        with ZipFile(self.legacy_jar, "w") as archive:
            archive.writestr(entry, bytes.fromhex("cafebabe0000") + major.to_bytes(2, "big"))
            archive.writestr("mcmod.info", json.dumps([mod]))

    def stage(self):
        release.stage(self.artifacts, self.bundle, self.targets, self.commit)

    def verify(self):
        return release.verify(self.bundle, self.targets, self.commit)

    def verify_named_targets(self, names):
        args = ["curseforge_release.py", "verify", str(self.bundle), "--scope", "legacy", "--targets", names]
        with patch("sys.argv", args), patch.object(release, "release_targets", return_value=self.targets), \
                patch.dict("os.environ", GITHUB_SHA=self.commit, GITHUB_OUTPUT=str(self.root / "output")):
            return release.main()

    def test_explicit_target_overrides_scope(self):
        self.stage()
        self.assertEqual(self.verify_named_targets("26.1.2-neoforge"), 0)
        output = dict(line.split("=", 1) for line in (self.root / "output").read_text().splitlines())
        self.assertEqual([row["target"] for row in json.loads(output["targets"])], ["26.1.2-neoforge"])

    def test_reject_invalid_explicit_targets(self):
        self.stage()
        for names in ("unknown", "26.1.2-neoforge, 26.1.2-neoforge", "26.1.2-neoforge,", " "):
            with self.subTest(names=names):
                self.assertEqual(self.verify_named_targets(names), 1)
                self.assertFalse((self.root / "output").exists())

    def test_explicit_target_still_checks_unselected_jar(self):
        self.stage()
        with (self.bundle / self.legacy_jar.name).open("ab") as archive:
            archive.write(b"changed")
        self.assertEqual(self.verify_named_targets("26.1.2-neoforge"), 1)
        self.assertFalse((self.root / "output").exists())

    def test_stage_and_verify(self):
        self.stage()
        targets = self.verify()["targets"]
        self.assertEqual(len(targets), 10)
        for target in targets:
            legacy = target["target"] == release.LEGACY
            name = "changelog-1.12.2-forge.md" if legacy else "changelog.md"
            self.assertEqual(target["changelog_file"], name)
            self.assertEqual(target["changelog_sha256"], release.sha256(self.bundle / name))
            if legacy:
                self.assertEqual(target["java"], "8")
                self.assertEqual(target["dependencies"], "mixinbooter(required){curseforge:419286}")
            elif target["loader"] == "fabric":
                self.assertEqual(target["dependencies"], "fabric-api(required){curseforge:306612}")
        summary = (self.root / "summary").read_text()
        for target in targets:
            self.assertIn(target["file"], summary)
        for notes in ("Notes for 2.2.", "Notes for 2.2-1.12.2."):
            self.assertIn(notes, summary)

    def test_reject_wrong_legacy_metadata_or_bytecode(self):
        for kwargs in ({"modid": "other"}, {"mcversion": "1.12"}, {"version": "2.1"}, {"major": 53},
                       {"entry": release.ENTRY_CLASS}):
            with self.subTest(kwargs=kwargs):
                self.write_legacy(**kwargs)
                with self.assertRaises((ValueError, KeyError)):
                    self.stage()

    def test_reject_missing_production_jar(self):
        self.legacy_jar.rename(self.legacy_jar.with_suffix(".dev.jar"))
        with self.assertRaises(ValueError):
            self.stage()

    def test_verify_rejects_extra_missing_and_modified_files(self):
        self.stage()
        extra = self.bundle / "devbridge.jar"
        extra.touch()
        with self.assertRaises(ValueError):
            self.verify()
        extra.unlink()
        for name in ("changelog.md", "changelog-1.12.2-forge.md", self.legacy_jar.name):
            path = self.bundle / name
            original = path.read_bytes()
            path.unlink()
            with self.assertRaises(ValueError):
                self.verify()
            path.write_bytes(original + b"changed")
            with self.assertRaises(ValueError):
                self.verify()
            path.write_bytes(original)

    def test_reject_swapped_manifest_changelog(self):
        self.stage()
        path = self.bundle / "release.json"
        metadata = json.loads(path.read_text())
        legacy = next(entry for entry in metadata["targets"] if entry["target"] == release.LEGACY)
        legacy.update(changelog_file="changelog.md", changelog_sha256=release.sha256(self.bundle / "changelog.md"))
        path.write_text(json.dumps(metadata))
        with self.assertRaises(ValueError):
            self.verify()
