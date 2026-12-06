import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import sys
import tomllib
from zipfile import BadZipFile, ZipFile


ROOT = Path(__file__).resolve().parents[2]
MOD_ID = "polyglottooltip"
VERSION_PATTERN = r"\d+(?:\.\d+){1,2}(?:-(?:alpha|beta|rc)[.-]?\d+(?:\.\d+)?)?"
JAR_METADATA = {"forge": "META-INF/mods.toml", "neoforge": "META-INF/neoforge.mods.toml"}
ENTRY_CLASS = "com/starskyxiii/polyglottooltip/PolyglotTooltip.class"

LEGACY = "1.12.2-forge"
LEGACY_ENTRY_CLASS = "com/starskyxiii/polyglottooltip/legacy/PolyglotTooltipMod.class"


def release_targets():
    settings = (ROOT / "settings.gradle.kts").read_text(encoding="utf-8")
    declarations = re.findall(
        r'^\s*version\("(?P<target>[\w.-]+)",\s*"(?P<minecraft>[\d.]+)"\)\.buildscript\s*=',
        settings,
        flags=re.MULTILINE,
    )
    targets = {}
    for target, minecraft in declarations:
        loader = target.rsplit("-", 1)[-1]
        if target != f"{minecraft}-{loader}" or loader not in {"fabric", *JAR_METADATA} or target in targets:
            raise ValueError(f"Invalid Stonecutter target: {target}")
        targets[target] = (minecraft, loader)
    if not targets:
        raise ValueError("No Stonecutter targets found.")
    targets[LEGACY] = ("1.12.2", "forge")
    return targets


def sha256(file):
    with file.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def release_file(jar, target, minecraft, loader):
    name = re.fullmatch(rf"{MOD_ID}-{re.escape(target)}-({VERSION_PATTERN})\.jar", jar.name)
    if not name:
        raise ValueError(f"Invalid production JAR name: {jar.name}")
    version = name[1]
    dependencies = ""
    with ZipFile(jar) as archive:
        with archive.open(LEGACY_ENTRY_CLASS if target == LEGACY else ENTRY_CLASS) as entry:
            header = entry.read(8)
        if len(header) != 8 or header[:4] != b"\xca\xfe\xba\xbe":
            raise ValueError(f"Invalid mod entry class in {jar.name}")
        java = int.from_bytes(header[6:8], "big") - 44
        if target == LEGACY:
            mod, = json.loads(archive.read("mcmod.info"))
            valid = java == 8 and (mod["modid"], mod["version"], mod["mcversion"]) == (MOD_ID, version, minecraft)
            dependencies = "mixinbooter(required){curseforge:419286}"
        elif loader == "fabric":
            mod = json.loads(archive.read("fabric.mod.json"))
            required = mod["depends"]
            valid = (mod["id"], mod["version"], mod["environment"]) == (MOD_ID, version, "client")
            valid = valid and required["minecraft"] in (minecraft, f"={minecraft}")
            valid = valid and "fabricloader" in required and required["java"] == f">={java}"
            if "fabric-api" in required:
                dependencies = "fabric-api(required){curseforge:306612}"
        else:
            metadata = tomllib.loads(archive.read(JAR_METADATA[loader]).decode("utf-8"))
            mod, = metadata["mods"]
            required = {dependency["modId"]: dependency["versionRange"] for dependency in metadata["dependencies"][MOD_ID]}
            valid = (mod["modId"], mod["version"]) == (MOD_ID, version) and loader in required
            valid = valid and required["minecraft"].startswith((f"[{minecraft},", f"[{minecraft}]"))
        if not valid or java < 8:
            raise ValueError(f"Packaged mod metadata disagrees with the release target: {jar.name}")
    return {"target": target, "file": jar.name, "version": version, "minecraft": minecraft, "loader": loader,
            "java": str(java), "dependencies": dependencies, "sha256": sha256(jar)}


def changelogs(version):
    sources = {
        "changelog.md": ROOT / "changelogs" / f"{version}.md",
        "changelog-1.12.2-forge.md": ROOT / "changelogs" / f"{version}-1.12.2.md",
    }
    for source in sources.values():
        if not any(line.strip() and not line.lstrip().startswith("#")
                   for line in source.read_text(encoding="utf-8").splitlines()):
            raise ValueError(f"Release notes are empty: {source.name}")
    return sources


def common_version(records):
    versions = {record["version"] for record in records}
    if len(versions) != 1:
        raise ValueError(f"Production JAR versions disagree: {sorted(versions)}")
    return versions.pop()


def manifest(records, commit, version, sources):
    hashes = {name: sha256(source) for name, source in sources.items()}
    for record in records:
        name = "changelog-1.12.2-forge.md" if record["target"] == LEGACY else "changelog.md"
        record.update(changelog_file=name, changelog_sha256=hashes[name])
    return {"commit": commit, "version": version, "targets": records}


def stage(artifacts, bundle, targets, commit):
    records = []
    for target, (minecraft, loader) in targets.items():
        files = list((artifacts / f"{MOD_ID}-{target}").glob("*.jar"))
        jars = [file for file in files if re.fullmatch(rf"{MOD_ID}-{re.escape(target)}-{VERSION_PATTERN}\.jar", file.name)]
        if len(jars) != 1:
            raise ValueError(f"Expected one production JAR for {target}, found {[jar.name for jar in jars]}.")
        records.append(release_file(jars[0], target, minecraft, loader))
    version = common_version(records)
    sources = changelogs(version)
    metadata = manifest(records, commit, version, sources)
    bundle.mkdir(parents=True)
    for entry in records:
        shutil.copyfile(artifacts / f"{MOD_ID}-{entry['target']}" / entry["file"], bundle / entry["file"])
    for name, source in sources.items():
        shutil.copyfile(source, bundle / name)
    (bundle / "release.json").write_text(json.dumps(metadata, indent=2) + "\n", encoding="utf-8")
    verify(bundle, targets, commit)
    if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(summary, "a", encoding="utf-8") as stream:
            stream.write(f"## PolyglotTooltip {metadata['version']}\n\nCommit `{commit}`\n\n")
            stream.write("| Production JAR | Java | SHA-256 |\n| --- | --- | --- |\n")
            for entry in records:
                stream.write(f"| `{entry['file']}` | {entry['java']} | `{entry['sha256']}` |\n")
            for source in sources.values():
                stream.write("\n" + source.read_text(encoding="utf-8") + "\n")


def verify(bundle, targets, commit):
    metadata = json.loads((bundle / "release.json").read_text(encoding="utf-8"))
    version = metadata["version"]
    if not re.fullmatch(VERSION_PATTERN, version):
        raise ValueError("Invalid release bundle version.")
    jars = {target: bundle / f"{MOD_ID}-{target}-{version}.jar" for target in targets}
    sources = changelogs(version)
    if {file.name for file in bundle.iterdir()} != {"release.json", *sources, *(jar.name for jar in jars.values())}:
        raise ValueError("The release bundle does not contain exactly the expected files.")
    records = [release_file(jars[target], target, *variants) for target, variants in targets.items()]
    expected = manifest(records, commit, version, sources)
    if expected != metadata or any(sha256(bundle / name) != sha256(source)
                                   for name, source in sources.items()):
        raise ValueError("Release bundle metadata or checksums do not match.")
    print(f"Verified {len(records)} production JARs and both changelogs for {version} ({commit}).")
    return metadata


def select_targets(records, scope, targets):
    if targets:
        names = [name.strip() for name in targets.split(",")]
        if "" in names:
            raise ValueError("Empty target name.")
        if len(names) != len(set(names)):
            raise ValueError("Duplicate target name.")
        by_name = {record["target"]: record for record in records}
        for name in names:
            if name not in by_name:
                raise ValueError(f"Unknown target: {name}")
        return [by_name[name] for name in names]
    if scope == "legacy":
        return [record for record in records if record["target"] == LEGACY]
    if scope == "modern":
        return [record for record in records if record["target"] != LEGACY]
    return records


def main():
    parser = argparse.ArgumentParser()
    commands = parser.add_subparsers(dest="command", required=True)
    staging = commands.add_parser("stage")
    staging.add_argument("artifacts", type=Path)
    staging.add_argument("bundle", type=Path)
    verifying = commands.add_parser("verify")
    verifying.add_argument("bundle", type=Path)
    verifying.add_argument("--scope", choices=("all", "modern", "legacy"), default="all")
    verifying.add_argument("--targets", default="", help="Comma-separated target names overriding --scope")
    args = parser.parse_args()
    try:
        commit = os.environ["GITHUB_SHA"]
        if not re.fullmatch(r"[a-f0-9]{40}", commit):
            raise ValueError("Invalid GITHUB_SHA.")
        targets = release_targets()
        if args.command == "stage":
            stage(args.artifacts, args.bundle, targets, commit)
        else:
            verified = verify(args.bundle, targets, commit)
            records = select_targets(verified["targets"], args.scope, args.targets)
            if output := os.environ.get("GITHUB_OUTPUT"):
                with open(output, "a", encoding="utf-8") as stream:
                    stream.write(f"version={verified['version']}\ntargets={json.dumps(records, separators=(',', ':'))}\n")
    except (BadZipFile, KeyError, OSError, TypeError, ValueError) as error:
        print(f"Release preparation failed: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
