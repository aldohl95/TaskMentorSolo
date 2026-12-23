import { after, before, test } from 'node:test';
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, readdirSync, readFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

const run = (command: string, args: string[]) => spawnSync(command, args, { encoding: 'utf8' });
const trace = (...positions: string[]) => run('npm', ['run', '--silent', 'trace', '--', ...positions]);

let folder = '';
let built = '';
let code: string[] = [];

before(() => {
  folder = mkdtempSync(join(tmpdir(), 'taskmentor-trace-test-'));
  const build = run('npx', ['vite', 'build', '--outDir', folder, '--emptyOutDir', '--logLevel', 'error']);
  assert.equal(build.status, 0, build.stderr);
  built = readdirSync(join(folder, 'assets')).find((name) => name.endsWith('.js')) ?? '';
  code = readFileSync(join(folder, 'assets', built), 'utf8').split('\n');
});

after(() => rmSync(folder, { recursive: true, force: true }));

const builtPosition = (text: string) => {
  const line = code.findIndex((each) => each.includes(text));
  return `${built}:${line + 1}:${(code[line] ?? '').indexOf(text) + 1}`;
};

const sourceLine = (file: string, text: string) =>
  readFileSync(file, 'utf8').split('\n').findIndex((each) => each.includes(text)) + 1;

test('built positions are turned into the lines of our own files', () => {
  const root = builtPosition('Missing #root element');
  const load = builtPosition("We couldn't load");

  const { stdout, status, stderr } = trace(root, load);

  assert.equal(status, 0, stderr);
  assert.deepEqual(stdout.trim().split('\n'), [
    `${root}  src/main.tsx:${sourceLine('src/main.tsx', 'Missing #root element')}`,
    `${load}  src/components/Loaded.tsx:${sourceLine('src/components/Loaded.tsx', "We couldn't load")}`
  ]);
});

test('a position from another version is refused instead of guessed', () => {
  const { stdout, stderr, status } = trace('index-AAAAAAAA.js:1:1');

  assert.equal(status, 1);
  assert.equal(stdout, '');
  assert.match(stderr, /This code builds index-.+\.js, not index-AAAAAAAA\.js/);
  assert.match(stderr, /Check out the version named in the report/);
});

test('anything that is not a position explains how to use it', () => {
  for (const args of [[], ['hello'], ['../../etc/passwd.js:1:1']]) {
    const { stderr, status } = trace(...args);
    assert.equal(status, 1);
    assert.match(stderr, /Usage: npm run trace -- index-AbCd1234\.js:78:48668/);
  }
});
