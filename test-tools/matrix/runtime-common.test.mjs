import test from 'node:test';
import assert from 'node:assert/strict';
import path from 'node:path';
import {sameOwned} from './runtime-common.mjs';

test('ownership accepts a relaunched JVM with the same nonce and directory', () => {
  const config = {fixture: path.resolve('fixture'), nonce: 'owned'}, owner = {pid: 42};
  const actual = {pid: 42, fixtureNonce: 'owned', gameDirectory: config.fixture};
  sameOwned({...actual, pid: 43}, config, owner);
  for (const patch of [{fixtureNonce: 'other'}, {gameDirectory: path.resolve('other')}])
    assert.throws(() => sameOwned({...actual, ...patch}, config, owner));
  const withoutNonce = {fixture: config.fixture};
  const client = {pid: 42, gameDirectory: config.fixture};
  sameOwned(client, withoutNonce, owner);
  assert.throws(() => sameOwned({...client, pid: 43}, withoutNonce, owner), /Unexpected client PID/);
});
