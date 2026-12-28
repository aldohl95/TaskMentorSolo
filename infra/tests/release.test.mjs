import { test } from 'node:test';
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { chmodSync, mkdirSync, mkdtempSync, readFileSync, writeFileSync } from 'node:fs';
import { createServer } from 'node:http';
import { tmpdir } from 'node:os';
import { delimiter, join } from 'node:path';

const PAGE = '<script src="/assets/index-new.js"></script>';
const daysAgo = (days) => new Date(Date.now() - days * 86_400_000).toISOString();

const FAKE_AWS = `#!/usr/bin/env node
const fs = require('fs');
const args = process.argv.slice(2);
const call = args.slice(0, 2).join(' ');
fs.appendFileSync(process.env.CALLS, JSON.stringify(args) + '\\n');
const plan = JSON.parse(process.env.PLAN);
if (plan.fails === call) process.exit(1);
if (call === 'ecs update-service') {
  const { maximumPercent } = JSON.parse(args[args.indexOf('--deployment-configuration') + 1]);
  const spreadsServers = args[args.indexOf('--availability-zone-rebalancing') + 1] !== 'DISABLED';
  if (maximumPercent <= 100 && spreadsServers) {
    console.error('Availability Zone Rebalancing does not support maximumPercent <= 100 %');
    process.exit(1);
  }
}
const running = plan.rolledBack ? 'arn:old' : 'arn:new';
const replies = {
  'rds describe-db-snapshots': { DBSnapshots: plan.copies ?? [] },
  'ecs describe-task-definition': { taskDefinition: { family: 'taskmentor', revision: 7, status: 'ACTIVE', taskDefinitionArn: 'arn:old',
    cpu: '1024', containerDefinitions: [{ name: 'server', image: 'registry/taskmentor:old', secrets: [{ name: 'JWT_SECRET', valueFrom: 'x' }] }] } },
  'ecs register-task-definition': { taskDefinition: { taskDefinitionArn: 'arn:new' } },
  'ecs describe-services': { services: [{ deployments: [{ taskDefinition: running, rolloutState: 'COMPLETED' }] }] }
};
console.log(JSON.stringify(replies[call] ?? {}));
`;

const release = async (plan = {}, env = {}) => {
  const dir = mkdtempSync(join(tmpdir(), 'release-'));
  writeFileSync(join(dir, 'aws'), FAKE_AWS);
  chmodSync(join(dir, 'aws'), 0o755);
  mkdirSync(join(dir, 'dist', 'assets'), { recursive: true });
  writeFileSync(join(dir, 'dist', 'index.html'), PAGE);
  writeFileSync(join(dir, 'calls'), '');
  const site = createServer((request, response) =>
    response.end(request.url === '/api/health' ? '{"status":"UP"}' : (plan.page ?? PAGE)));
  await new Promise((ready) => site.listen(0, ready));
  const run = spawn(process.execPath, [new URL('../release.mjs', import.meta.url).pathname], {
    env: { ...process.env, PATH: dir + delimiter + process.env.PATH, CALLS: join(dir, 'calls'), PLAN: JSON.stringify(plan),
      IMAGE: 'registry/taskmentor:new', PAGES: join(dir, 'dist'), SITE_BUCKET: 'site', WAIT_SECONDS: '0', TRIES: '2',
      SITE_URL: `http://localhost:${site.address().port}`, ...env }
  });
  let output = '';
  run.stdout.on('data', (text) => (output += text));
  run.stderr.on('data', (text) => (output += text));
  const code = await new Promise((done) => run.on('close', done));
  site.close();
  const calls = readFileSync(join(dir, 'calls'), 'utf8').trim().split('\n').map((line) => JSON.parse(line));
  return { code, output, calls, names: calls.map((args) => args.slice(0, 2).join(' ')) };
};

const option = (args, name) => args[args.indexOf(name) + 1];
const find = (calls, name) => calls.find((args) => args.slice(0, 2).join(' ') === name);

test('copies the database, then changes the server, then the pages, with index.html last', async () => {
  const { code, output, calls, names } = await release();
  assert.equal(code, 0, output);
  const order = ['rds create-db-snapshot', 'rds wait', 'ecs update-service', 's3 cp'].map((name) => names.indexOf(name));
  assert.deepEqual(order, [...order].sort((a, b) => a - b));
  assert.ok(!order.includes(-1));
  assert.match(calls.filter(([service]) => service === 's3').at(-1)[2], /index\.html$/);
});

test('changes only the version of the server, and keeps its settings', async () => {
  const { calls } = await release();
  const sent = JSON.parse(option(find(calls, 'ecs register-task-definition'), '--cli-input-json'));
  assert.deepEqual(sent, { family: 'taskmentor', cpu: '1024',
    containerDefinitions: [{ name: 'server', image: 'registry/taskmentor:new', secrets: [{ name: 'JWT_SECRET', valueFrom: 'x' }] }] });
});

test('fails and leaves the pages alone when AWS went back to the old server', async () => {
  const { code, output, names } = await release({ rolledBack: true });
  assert.equal(code, 1);
  assert.match(output, /went back to the old version/);
  assert.ok(!names.includes('s3 cp'));
});

test('leaves the server alone when the database copy fails', async () => {
  const { code, names } = await release({ fails: "rds wait" });
  assert.equal(code, 1);
  assert.ok(!names.includes('ecs update-service'));
});

test('starts the new server first, unless told to stop the old one first', async () => {
  const limits = async (env) => {
    const { code, output, calls } = await release({}, env);
    assert.equal(code, 0, output);
    const { minimumHealthyPercent, maximumPercent } = JSON.parse(option(find(calls, 'ecs update-service'), '--deployment-configuration'));
    return [minimumHealthyPercent, maximumPercent];
  };
  assert.deepEqual(await limits({}), [100, 200]);
  assert.deepEqual(await limits({ STOP_FIRST: 'true' }), [0, 100]);
});

test('deletes its own database copies after 7 days, and nothing else', async () => {
  const { calls } = await release({ copies: [
    { DBSnapshotIdentifier: 'release-old', SnapshotCreateTime: daysAgo(8) },
    { DBSnapshotIdentifier: 'release-recent', SnapshotCreateTime: daysAgo(6) },
    { DBSnapshotIdentifier: 'made-by-hand', SnapshotCreateTime: daysAgo(90) }] });
  const deleted = calls.filter((args) => args[1] === 'delete-db-snapshot').map((args) => option(args, '--db-snapshot-identifier'));
  assert.deepEqual(deleted, ['release-old']);
});

test('fails when visitors still get the old page', async () => {
  const { code, output } = await release({ page: 'the old page' });
  assert.equal(code, 1);
  assert.match(output, /old page/);
});
