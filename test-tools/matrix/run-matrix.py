from pathlib import Path
import argparse
import datetime
import hashlib
import json
import os
import re
import shutil
import socket
import subprocess
import sys
import time
import uuid
import tempfile

sys.dont_write_bytecode = True
from matrix_paths import HERE, ROOT, PRODUCT, INSTANCES, SLOTS

PRISM = Path(os.getenv('PT_MATRIX_PRISM') or Path.home() / '.local/bin/prism-agent-launch.exe')
BRIDGE = ROOT / 'test-tools/legacy112/bridge/build/libs/polyglot-devbridge-1.12.2-1.0.0-production.jar'
CONTROLLER = HERE / 'live-controller.mjs'
PORT = 19594
HIDDEN = '.core-hidden'
CANDIDATE = 'polyglottooltip-core-check.jar'
FILTER_TIME = re.compile(r'^\[(\d\d):(\d\d):(\d\d)\].*Building ingredient filter(?: and search trees)? took ([\d.]+) (ms|s)\b')
OWN_LINE = re.compile(r'/(WARN|ERROR|FATAL)\] \[polyglottooltip\]')
WARN_LINE = re.compile(r'/(WARN|ERROR|FATAL)\]')


def now():
    return datetime.datetime.now(datetime.timezone.utc).isoformat()


def sha(path):
    digest = hashlib.sha256()
    with path.open('rb') as stream:
        for part in iter(lambda: stream.read(1 << 20), b''):
            digest.update(part)
    return digest.hexdigest()


def write(path, value):
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2), encoding='utf-8')


def read(path):
    return json.loads(path.read_text(encoding='utf-8')) if path.is_file() else None


def processes(instance):
    query = ("@(Get-CimInstance Win32_Process -Filter \"Name='java.exe' OR Name='javaw.exe'\" | Where-Object { $_.CommandLine -and "
             "$_.CommandLine -like '*" + instance + "*' } | Select-Object -ExpandProperty ProcessId) | ConvertTo-Json -Compress")
    text = subprocess.check_output(['powershell', '-NoProfile', '-Command', query], text=True).strip()
    if not text: return []
    value = json.loads(text)
    return value if isinstance(value, list) else [value]


def port_free():
    with socket.socket() as probe:
        try:
            probe.bind(('127.0.0.1', PORT))
            return True
        except OSError:
            return False


def listing(folder):
    return set(os.listdir(folder)) if folder.is_dir() else set()


def tree(folder):
    return {str(path.relative_to(folder)).replace('\\', '/'): sha(path) for path in folder.rglob('*') if path.is_file()}


def languages_of(game):
    cfg = game / 'config' / 'polyglottooltip.cfg'
    if not cfg.is_file(): return ['en_us']
    lines = cfg.read_text(encoding='utf-8', errors='replace').splitlines()
    for index, line in enumerate(lines):
        if re.match(r'\s*S:displayLanguage\s*<\s*$', line):
            values = []
            for entry in lines[index + 1:]:
                if entry.strip() == '>': break
                if entry.strip(): values.append(entry.strip())
            return values or ['en_us']
    return ['en_us']


def replace_option(path, key, value):
    """Rewrite an existing S:<key>=... line of a Forge config; returns False when the file or the line is missing."""
    if not path.is_file(): return False
    text = path.read_text(encoding='utf-8')
    changed, count = re.subn(r'(?m)^(\s*S:' + re.escape(key) + r'=).*$', lambda match: match.group(1) + value, text)
    if count: path.write_text(changed, encoding='utf-8')
    return bool(count)


def filter_times(log):
    times = []
    for line in log.read_text(encoding='utf-8', errors='replace').splitlines():
        match = FILTER_TIME.match(line)
        if match:
            value = float(match.group(4)) * (1000 if match.group(5) == 's' else 1)
            times.append(dict(at=':'.join(match.group(1, 2, 3)), ms=round(value, 1), line=line[:200]))
    return times


def product_lines(log):
    """Warnings and above from the product's own logger, and WARN or above from any logger that names the product."""
    found = []
    for line in log.read_text(encoding='utf-8', errors='replace').splitlines():
        if OWN_LINE.search(line) or (WARN_LINE.search(line) and 'polyglottooltip' in line.lower()
                                     and 'testbridge' not in line and 'devbridge' not in line.lower()):
            found.append(line[:400])
    return found


def run_pack(key, mode, folder, args):
    instance = SLOTS[key]["instance"]
    attempt = folder.name + "-" + mode
    game = INSTANCES / instance / 'minecraft'
    assert instance.startswith('PT-Matrix-'), 'only PT-Matrix-* clones are touched'
    assert game.is_dir(), 'No such instance: ' + instance
    assert not processes(instance), instance + ' is already running'
    assert port_free(), 'port %d is in use' % PORT
    mods = game / 'mods'
    products = sorted(path for path in mods.glob('polyglottooltip-*.jar') if path.suffix == '.jar')
    assert len(products) <= 1, 'more than one product jar in ' + str(mods)
    assert not (mods / CANDIDATE).exists(), 'a candidate jar is already installed'
    existing_bridges = list(mods.glob('polyglot-devbridge-*.jar'))
    if existing_bridges and existing_bridges != [mods / BRIDGE.name]:
        raise ValueError('Unexpected bridge installation: ' + str(existing_bridges))
    old_bridge_sha = sha(existing_bridges[0]) if existing_bridges else None
    assert not list(mods.glob('*' + HIDDEN)), 'a hidden product jar is already present; restore it first'
    settings = game / 'polyglot-devbridge.properties'
    assert not settings.exists(), 'polyglot-devbridge.properties already exists'
    original_worlds = listing(game / 'saves')
    jar = Path(args.jar)
    assert jar.is_file(), 'candidate jar missing: ' + str(jar)
    assert BRIDGE.is_file(), 'bridge jar missing: ' + str(BRIDGE)
    run = folder / (key + "-" + mode)
    run.mkdir()
    backup = run / "backup"
    candidate = mods / CANDIDATE
    bridge_target = mods / BRIDGE.name
    nonce = str(uuid.uuid4())
    world = 'pt112-core-' + attempt
    assert world not in original_worlds, 'matrix world name already in use'
    languages = languages_of(game)
    started = time.time()
    crashes_before = listing(game / 'crash-reports')
    shots_before = listing(game / 'screenshots')
    hidden = None
    hidden_bridge = None
    code = None
    crash = None
    before = tree(game / 'config')
    directories = {path.relative_to(game / 'config') for path in (game / 'config').rglob('*') if path.is_dir()}
    options = game / 'options.txt'
    options_sha = sha(options) if options.is_file() else None
    original_sha = sha(products[0]) if products else None
    backed_up = False
    try:
        shutil.copytree(game / 'config', backup / 'config')
        if options.is_file(): shutil.copy2(options, backup / 'options.txt')
        assert tree(backup / 'config') == before, 'config backup differs from the clone'
        assert not options.is_file() or sha(backup / 'options.txt') == options_sha
        backed_up = True
        if key == 'nomiceu':
            # Reproduce the reported Simplified Chinese primary and English secondary tooltip.
            cfg = game / 'config/polyglottooltip.cfg'
            text, count = re.subn(r'(?ms)^( +S:displayLanguage <)[^>]*>', r'\1\n        en_us\n     >', cfg.read_text(encoding='utf-8'))
            if count != 1: raise ValueError('Expected one displayLanguage list')
            cfg.write_text(text, encoding='utf-8')
            languages = languages_of(game)
            text, count = re.subn(r'(?m)^lang:.*$', 'lang:zh_cn', options.read_text(encoding='utf-8'))
            if count != 1: raise ValueError('Expected one primary language')
            options.write_text(text, encoding='utf-8')
        if products:
            hidden = products[0].with_name(products[0].name + HIDDEN)
            products[0].rename(hidden)
        if existing_bridges:
            backup_bridge = bridge_target.with_name(bridge_target.name + HIDDEN)
            bridge_target.rename(backup_bridge)
            hidden_bridge = backup_bridge
        shutil.copy2(jar, candidate)
        shutil.copy2(BRIDGE, bridge_target)
        overrides = dict(jeiTooltipSearch=replace_option(game / 'config/jei/jei.cfg', 'tooltipSearchMode', 'REQUIRE_PREFIX'),
                         aeSearchTooltips=replace_option(game / 'config/AppliedEnergistics2/AppliedEnergistics2.cfg', 'SEARCH_TOOLTIPS', 'NO'))
        if not all(overrides.values()):
            raise ValueError('Required JEI or AE2 search setting is missing')
        if 'hei-low-memory' in SLOTS[key]['extraModes']:
            cfg = game / 'config/jei/jei.cfg'
            value = 'true' if mode == 'hei-low-memory' else 'false'
            text, count = re.subn(r'(?m)^(\s*B:ultraLowMemoryUsage=).*$', lambda m: m[1] + value, cfg.read_text(encoding='utf-8'))
            if count != 1:
                raise ValueError('Expected one HEI ultraLowMemoryUsage setting')
            cfg.write_text(text, encoding='utf-8')
        settings.write_text('clientdevbridge.enabled=true\nclientdevbridge.port=%d\nclientdevbridge.timeoutSeconds=2400\n'
                            'clientdevbridge.lifecycleTimeoutSeconds=1200\nclientdevbridge.nameTrace=false\n'
                            'clientdevbridge.fixtureNonce=%s\n' % (PORT, nonce), encoding='utf-8')
        write(run / 'config.json', dict(pack=key, instance=instance, fixture=str(game), port=PORT, nonce=nonce, worldName=world,
                                        attempt=attempt, scenario='matrix', mode=mode, slot=SLOTS[key], rsFluids=True, languages=languages,
                                        overrides=[], configOverrides=overrides,
                                        candidate=str(jar), candidateSha=sha(jar),
                                        bridge=BRIDGE.name, bridgeSha=sha(BRIDGE),
                                        hiddenProduct=(hidden.name if hidden else None), hiddenProductSha=(sha(hidden) if hidden else None)))
        launcher = subprocess.Popen([str(PRISM), '--dir', str(INSTANCES.parent), '--launch', instance], creationflags=subprocess.CREATE_NO_WINDOW, stdin=subprocess.DEVNULL,
                         stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        pids = []
        deadline = time.time() + 180
        while not pids and time.time() < deadline:
            if launcher.poll() not in (None, 0):
                raise RuntimeError('Prism helper failed with exit ' + str(launcher.returncode))
            time.sleep(2)
            pids = processes(instance)
        assert pids, instance + ' did not start'
        write(run / 'process.json', dict(pid=pids[0], nonce=nonce, gameDirectory=str(game)))
        controller = subprocess.Popen(['node', str(CONTROLLER), str(run)], cwd=ROOT, creationflags=subprocess.CREATE_NO_WINDOW,
                                      stdout=(run / 'controller.log').open('w', encoding='utf-8'), stderr=subprocess.STDOUT)
        seen = False
        launched_at = time.time()
        while controller.poll() is None:
            time.sleep(3)
            fresh = sorted(listing(game / 'crash-reports') - crashes_before)
            if fresh:
                report = game / 'crash-reports' / fresh[-1]
                crash = dict(report=str(report), head=report.read_text(encoding='utf-8', errors='replace').splitlines()[:60])
                write(run / 'crash.json', crash)
                controller.terminate()
                break
            running = bool(processes(instance))
            seen = seen or running
            if not running and (seen or time.time() - launched_at > 120) and not (run / 'before-quit.json').is_file():
                crash = dict(report=None, head=[instance + ' exited before the controller finished'])
                write(run / 'crash.json', crash)
                controller.terminate()
                break
        try: code = controller.wait(timeout=60)
        except subprocess.TimeoutExpired: controller.kill(); code = controller.wait()
        for _ in range(80):
            if not processes(instance): break
            time.sleep(3)
        for pid in set(pids) & set(processes(instance)):
            subprocess.run(['taskkill', '/PID', str(pid)], creationflags=subprocess.CREATE_NO_WINDOW, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        for _ in range(40):
            if not processes(instance): break
            time.sleep(3)
    finally:
        alive = bool(processes(instance))
        if settings.exists() and not alive: settings.unlink()
        if not alive and (not existing_bridges or hidden_bridge is not None):
            if bridge_target.is_file(): bridge_target.unlink()
            if hidden_bridge is not None: hidden_bridge.rename(bridge_target)
        if candidate.is_file() and not alive: candidate.unlink()
        restored = None
        if hidden is not None and hidden.is_file() and not alive:
            original = hidden.with_name(hidden.name[:-len(HIDDEN)])
            if not original.exists(): hidden.rename(original)
            restored = original.is_file() and not hidden.exists() and sha(original) == original_sha
        configs = None
        if backed_up and not alive:
            after = tree(game / 'config')
            changed = sorted(path for path, digest in before.items() if after.get(path) != digest)
            created = sorted(path for path in after if path not in before)
            for path in changed:
                target = game / 'config' / path
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copy2(backup / 'config' / path, target)
            for path in created:
                (game / 'config' / path).unlink()
            for relative in directories:
                (game / 'config' / relative).mkdir(parents=True, exist_ok=True)
            for path in sorted((p for p in (game / 'config').rglob('*') if p.is_dir()), key=lambda p: -len(p.parts)):
                if path.relative_to(game / 'config') not in directories and not any(path.iterdir()):
                    path.rmdir()
            if options_sha is None and options.is_file(): options.unlink()
            if options_sha and (not options.is_file() or sha(options) != options_sha): shutil.copy2(backup / 'options.txt', options)
            same = tree(game / 'config') == before and ((sha(options) if options.is_file() else None) == options_sha)
            configs = dict(changed=changed, created=created, restored=same)
            if same: shutil.rmtree(backup, ignore_errors=True)
        if not alive and (game / 'logs' / 'latest.log').is_file():
            shutil.copy2(game / 'logs' / 'latest.log', run / 'latest.log')
        shots = sorted(listing(game / 'screenshots') - shots_before)
        if shots and not alive:
            (run / 'screenshots').mkdir(exist_ok=True)
            for shot in shots: shutil.move(str(game / 'screenshots' / shot), str(run / 'screenshots' / shot))
        save = game / 'saves' / world
        removed_world = None
        if save.is_dir() and not alive:
            shutil.rmtree(save, ignore_errors=True)
            removed_world = not save.exists()
        left = dict(java=processes(instance), bridge=[path.name for path in mods.glob('polyglot-devbridge*.jar') if path not in existing_bridges],
                    candidate=candidate.exists(), hidden=[path.name for path in mods.glob('*' + HIDDEN)],
                    properties=settings.exists(), worlds=[name for name in listing(game / 'saves') if name.startswith('pt112-') and name not in original_worlds],
                    products=[path.name for path in mods.glob('polyglottooltip-*.jar')])
        clean = (not left['java'] and not left['bridge'] and not left['candidate'] and not left['hidden'] and not left['properties']
                 and (not old_bridge_sha or (bridge_target.is_file() and sha(bridge_target) == old_bridge_sha))
                 and original_worlds.issubset(listing(game / 'saves')) and not left['worlds'] and (configs or {}).get('restored') and (hidden is None or restored))
        write(run / 'restoration.json', dict(at=now(), productRestored=restored, configs=configs, worldRemoved=removed_world,
                                             screenshots=shots, left=left, clean=bool(clean), controllerExit=code))
    log = run / 'latest.log'
    lines = product_lines(log) if log.is_file() else None
    times = filter_times(log) if log.is_file() else []
    write(run / 'log-check.json', dict(productLines=lines, ingredientFilter=times))
    summary = read(run / 'summary.json')
    result = dict(run=run.name, pack=key, instance=instance, mode=mode, elapsedS=round(time.time() - started), controller=code,
                  crash=crash, productLines=None if lines is None else len(lines), ingredientFilterMs=[entry['ms'] for entry in times],
                  clean=bool(clean), pass_=bool(summary and summary.get('pass')) and code == 0 and not crash and lines == [] and bool(clean),
                  failures=(summary or {}).get('failures'))
    print(json.dumps(result, ensure_ascii=False), flush=True)
    return result



def coverage_diff(data, prior):
    if not data or not data['stacks'] or data['errors'] or data.get('sourceError'):
        raise ValueError('missing coverage, empty inventory or probe errors')
    current = dict(share=data['share'], misses={row['name']: row['misses'] for row in data['topMissClasses']})
    problems = []
    if prior:
        if prior['share'] - current['share'] > 0.002 + 1e-12:
            problems.append('coverage fell by more than 0.2 percentage points')
        problems.extend(name for name, misses in current['misses'].items() if misses - prior['misses'].get(name, 0) >= 5)
    return current, problems


def main():
    parser = argparse.ArgumentParser(description='Run the seven live checks on fixed Prism test slots.')
    parser.add_argument('slot', choices=['all', *SLOTS], default='all', nargs='?')
    parser.add_argument('--jar', type=Path, default=PRODUCT)
    parser.add_argument('--profile', choices=['smoke', 'full'], default='smoke')
    parser.add_argument('--output', type=Path, default=Path(tempfile.gettempdir()) / 'polyglot-matrix')
    parser.add_argument('--update-baseline', action='store_true')
    args = parser.parse_args()
    if os.name != 'nt' or not __debug__ or not PRISM.is_file():
        parser.error('Windows, Python without -O and prism-agent-launch.exe are required')
    import msvcrt
    # Lock the shared port for the complete staging, launch and restore transaction.
    lock = open(Path(tempfile.gettempdir()) / 'pt-matrix-19594.lock', 'a+b')
    lock.seek(0)
    msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
    args.output.mkdir(parents=True, exist_ok=True)
    folder = args.output / ('matrix-' + datetime.datetime.now().strftime('%Y%m%d-%H%M%S-%f'))
    folder.mkdir()
    keys = list(SLOTS) if args.slot == 'all' else [args.slot]
    baselines = {key: HERE / 'baselines' / ('coverage-' + key + '.json') for key in keys}
    previous = {key: read(path) or {} for key, path in baselines.items()}
    updated = {key: values.copy() for key, values in previous.items()}
    rows = ['# Live matrix', '', '| Slot / mode | Check | Result |', '|---|---|---|']
    failed = False
    first = True
    for key in keys:
        for mode in ['smoke'] + (SLOTS[key]['extraModes'] if args.profile == 'full' else []):
            if not first:
                time.sleep(30)
            first = False
            label = key + '-' + mode
            run = folder / label
            try:
                result = run_pack(key, mode, folder, args)
                summary = read(run / 'summary.json') or {}
                for dimension in ('health', 'hud', 'viewer', 'storage', 'keys', 'containers', 'coverage'):
                    ok = summary.get(dimension, {}).get('pass') is True
                    check = summary.get(dimension, {})
                    detail = check.get('error', '')
                    if isinstance(check.get('checks'), dict):
                        detail = detail or ', '.join(name for name, sub in check['checks'].items() if not sub.get('pass'))
                    status = 'PASS' if ok else 'FAIL ' + str(detail or '')
                    if dimension not in summary:
                        status = 'No final result'
                    rows.append(f"| {label} | {dimension} | {status} |")
                    failed |= not ok
                status = 'PASS' if result['pass_'] else 'FAIL'
                rows.append(f"| {label} | Run and restoration | {status}, controller={result['controller']}, "
                            f"product log warnings/errors={result['productLines']}, restored={result['clean']} |")
                failed |= not result['pass_']
                current, problems = coverage_diff(read(run / 'coverage.json'), previous[key].get(mode))
                if not args.update_baseline and mode not in previous[key]:
                    problems.append('missing baseline; run --update-baseline')
                if problems:
                    raise ValueError(', '.join(problems))
                updated[key][mode] = current
                diff_status = 'PASS' if mode in previous[key] else 'Initial measurement'
                rows.append(f'| {label} | Coverage diff | {diff_status} |')
            except Exception as error:
                failed = True
                rows.append(f'| {label} | Run | FAIL {str(error).replace(chr(10), " ")} |')
            (folder / 'matrix-report.md').write_text('\n'.join(rows) + '\n', encoding='utf-8')
    if args.update_baseline and not failed:
        for key, path in baselines.items():
            path.parent.mkdir(exist_ok=True)
            tmp = path.with_suffix('.tmp')
            write(tmp, updated[key])
            tmp.replace(path)
    (folder / '.matrix-finished').touch()
    finished = sorted(path.parent for path in args.output.glob('matrix-*/.matrix-finished'))
    for old in finished[:-5]:
        if not any(old.glob('*/backup')) and old.resolve().parent == args.output.resolve():
            shutil.rmtree(old)
    print(folder / 'matrix-report.md')
    return int(failed)


if __name__ == '__main__':
    raise SystemExit(main())
