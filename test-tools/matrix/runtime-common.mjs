import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import path from 'node:path';

export const read = async file => JSON.parse(await fs.readFile(file, 'utf8'));
export const save = async (file, value) => fs.writeFile(file, JSON.stringify(value, null, 2) + '\n', {flag: 'wx'});
export const pause = ms => new Promise(resolve => setTimeout(resolve, ms));

const normalized = value => path.resolve(value).toLowerCase();

export function sameOwned(actual, config, owner) {
  assert.equal(actual.fixtureNonce, config.nonce, 'Unexpected fixture nonce');
  assert.equal(normalized(actual.gameDirectory), normalized(config.fixture), 'Unexpected game directory');
  // A Cleanroom relaunch can hand the game to a child JVM. Use the PID when the launcher issued no nonce.
  if (!config.nonce) assert.equal(String(actual.pid), String(owner.pid), 'Unexpected client PID');
}
