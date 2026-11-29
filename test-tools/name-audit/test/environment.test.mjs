import {test} from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {validateIdentity} from '../runner/environment.mjs';
import {argumentsFor, makeProfile, pruneEvidence} from '../runner/run.mjs';
test('unknown arguments are rejected before launch', () => {
  assert.throws(() => argumentsFor(['--limit', '10']));
  assert.deepEqual(argumentsFor(['--strict']), {strict: true, timestamped: false, keep: 10});
  assert.deepEqual(argumentsFor(['--timestamped-instances', '--prune-evidence', '2']), {strict: false, timestamped: true, keep: 2});
  assert.throws(() => argumentsFor(['--prune-evidence', '0']));
});
test('three slots reset audit inputs and the audit world on reuse', async t => {
  const instancesDir = await fs.mkdtemp(path.join(os.tmpdir(), 'pt-slots-'));
  t.after(() => fs.rm(instancesDir, {recursive: true, force: true}));
  const setup = {config: {instancesDir, basePort: 20000, javaExecutable: 'java'}, lock: {}, artifacts: []};
  for (const [i, name] of ['native-en', 'native-zh', 'polyglot-zh'].entries()) {
    const profile = await makeProfile(setup, name, i);
    const game = profile.gameDir;
    for (const dir of ['saves/CDB-name-audit', 'saves/other']) await fs.mkdir(path.join(game, dir), {recursive: true});
    for (const file of ['mods/stale.jar', 'config/stale.cfg', 'options.txt']) await fs.writeFile(path.join(game, file), 'stale');
    const next = await makeProfile(setup, name, i);
    assert.equal(next.gameDir, game);
    assert.notEqual(next.session, profile.session);
    assert.deepEqual(await fs.readdir(path.join(game, 'mods')), []);
    assert.deepEqual(await fs.readdir(path.join(game, 'config')), ['polyglottooltip-client.toml']);
    assert.deepEqual(await fs.readdir(path.join(game, 'saves')), ['other']);
    assert.match(await fs.readFile(path.join(game, 'options.txt'), 'utf8'), /^lang:/);
  }
  assert.equal((await fs.readdir(instancesDir)).length, 3);
  await makeProfile(setup, 'native-en', 0, 'debug');
  assert.equal((await fs.readdir(instancesDir)).length, 4);
});
test('retention prunes only older timestamped evidence directories', async t => {
  const parent = await fs.mkdtemp(path.join(os.tmpdir(), 'pt-evidence-'));
  t.after(() => fs.rm(parent, {recursive: true, force: true}));
  const runs = ['01', '02', '03'].map(day => `2026-11-${day}T00-00-00-000Z`);
  for (const name of [...runs, 'notes']) await fs.mkdir(path.join(parent, name));
  await pruneEvidence(parent, runs[2], 2);
  assert.deepEqual((await fs.readdir(parent)).sort(), [...runs.slice(1), 'notes']);
});
test('foreign sessions, directories, language and versions are rejected', () => {
  const profile = {name: 'native-en', session: 'ours', gameDir: 'test/profile', language: 'en_us', artifacts: []};
  const identity = {session: 'ours', gameDir: 'test/profile', language: 'en_us', pid: 123, mods: {minecraft: {version: '1.21.1'}, neoforge: {version: '21.1.249'}}};
  validateIdentity(identity, profile);
  for (const patch of [{session: 'foreign'}, {gameDir: 'elsewhere'}, {language: 'zh_cn'}, {mods: {...identity.mods, polyglottooltip: {version: '2.0'}}}]) assert.throws(() => validateIdentity({...identity, ...patch}, profile));
});
