"""Compile the offline inspector against the existing Gradle cache and scan the requested slots."""
import argparse
import hashlib
import os
import sys
import subprocess
import tempfile
import time
from pathlib import Path

sys.dont_write_bytecode = True
from matrix_paths import HERE, INSTANCES, PRODUCT, SLOTS


def classpath():
    cache = Path(os.getenv('GRADLE_USER_HOME') or Path.home() / '.gradle') / 'caches/modules-2/files-2.1'
    jars = []
    for group, module in [('org.ow2.asm', 'asm'), ('org.ow2.asm', 'asm-tree'), ('com.google.code.gson', 'gson')]:
        versions = sorted((cache / group / module).glob('*'), key=lambda p: tuple(
            int(part) for part in p.name.split('.') if part.isdigit()), reverse=True)
        jar = next((j for v in versions for j in v.glob('*/' + module + '-' + v.name + '.jar')), None)
        if not jar:
            raise FileNotFoundError(f'{module} missing in {cache}; build the legacy project first')
        jars.append(str(jar))
    source = HERE / 'MatrixInspector.java'
    stamp = hashlib.sha256(source.read_bytes() + repr(jars).encode()).hexdigest()[:20]
    classes = Path(tempfile.gettempdir()) / 'pt-matrix-inspector' / stamp
    classes.mkdir(parents=True, exist_ok=True)
    cp = os.pathsep.join(jars)
    if not (classes / 'compiled').exists():
        subprocess.run([jdk('javac'), '--release', '17', '-encoding', 'UTF-8', '-cp', cp, '-d', str(classes), str(source)], check=True)
        (classes / 'compiled').touch()
    return str(classes) + os.pathsep + cp


def jdk(tool):
    return str(Path(os.environ['JAVA_HOME']) / 'bin' / tool) if 'JAVA_HOME' in os.environ else tool


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('slot', choices=['all', *SLOTS], default='all', nargs='?')
    parser.add_argument('--jar', type=Path, default=PRODUCT)
    args = parser.parse_args()
    cp = classpath()
    failed = False
    for key in SLOTS if args.slot == 'all' else [args.slot]:
        start = time.monotonic()
        mods = INSTANCES / SLOTS[key]['instance'] / 'minecraft/mods'
        check = subprocess.run([jdk('java'), '-cp', cp, 'MatrixInspector', str(args.jar), str(mods),
                                str(HERE / 'slots.json'), key, str(HERE / 'known-gaps.json')])
        print(f'{key}: {time.monotonic() - start:.2f}s, exit {check.returncode}', flush=True)
        failed |= check.returncode != 0
    return int(failed)


if __name__ == '__main__':
    raise SystemExit(main())
