import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { chmodSync, existsSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { delimiter, join } from 'node:path';

const FAKE_AWS = `#!/usr/bin/env node
const fs = require('fs');
const args = process.argv.slice(2);
const file = args[args.indexOf('--cli-input-json') + 1].replace('file://', '');
const input = args.includes('--cli-input-json') ? JSON.parse(fs.readFileSync(file, 'utf8')) : null;
fs.appendFileSync(process.env.CALLS, JSON.stringify({ call: args[1], args, input, file }) + '\\n');
if (process.env.FAILS === args[1]) process.exit(1);
if (args[1] === 'create-access-key') console.log(JSON.stringify({ AccessKey: { AccessKeyId: 'KEYID', SecretAccessKey: 'exampleSecretKey' } }));
`;

const run = (fails = '') => {
  const dir = mkdtempSync(join(tmpdir(), 'email-'));
  writeFileSync(join(dir, 'aws'), FAKE_AWS);
  chmodSync(join(dir, 'aws'), 0o755);
  writeFileSync(join(dir, 'calls'), '');
  const { status, stdout, stderr } = spawnSync(process.execPath, [new URL('../email-password.mjs', import.meta.url).pathname], {
    encoding: 'utf8', env: { ...process.env, PATH: dir + delimiter + process.env.PATH, CALLS: join(dir, 'calls'), FAILS: fails }
  });
  const calls = readFileSync(join(dir, 'calls'), 'utf8').trim().split('\n').filter(Boolean).map((line) => JSON.parse(line));
  return { status, output: stdout + stderr, calls };
};

test('saves both halves encrypted, and never shows them or puts them on a command line', () => {
  const { status, output, calls } = run();
  assert.equal(status, 0, output);
  const saved = calls.filter(({ call }) => call === 'put-parameter').map(({ input }) => input);
  assert.deepEqual(saved.map(({ Name, Type }) => [Name, Type]), [['/taskmentor/email-username', 'SecureString'], ['/taskmentor/email-password', 'SecureString']]);
  assert.ok(!calls.some(({ input, file }) => input && existsSync(file)));
  assert.equal(saved[0].Value, 'KEYID');
  assert.equal(saved[1].Value, 'BC1nQj1EvN7NEVttHrTaIyzVZmueJKInU+guSztcUhUD');
  for (const secret of ['exampleSecretKey', saved[1].Value]) {
    assert.ok(!output.includes(secret));
    assert.ok(!calls.some(({ args }) => args.join(' ').includes(secret)));
  }
});

test('removes the new key when it cannot be saved, so none is left behind', () => {
  const { status, calls } = run('put-parameter');
  assert.equal(status, 1);
  const removed = calls.find(({ call }) => call === 'delete-access-key');
  assert.ok(removed?.args.includes('KEYID'));
});
