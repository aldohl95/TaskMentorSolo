import { execFileSync } from 'node:child_process';
import { readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { setTimeout as wait } from 'node:timers/promises';

const { IMAGE, PAGES, SITE_BUCKET, SITE_URL, STOP_FIRST, WAIT_SECONDS = '10', TRIES = '90' } = process.env;
const APP = 'taskmentor';
const KEEP_COPIES_MS = 7 * 24 * 60 * 60 * 1000;

const aws = (...args) => {
  const reply = execFileSync('aws', args, { encoding: 'utf8', stdio: ['ignore', 'pipe', 'inherit'] });
  return reply.trim().startsWith('{') ? JSON.parse(reply) : {};
};

const until = async (check, failure) => {
  for (let tries = 0; tries < Number(TRIES); tries++) {
    if (await check()) return;
    await wait(Number(WAIT_SECONDS) * 1000);
  }
  throw new Error(failure);
};

const copyDatabase = () => {
  const copy = `release-${new Date().toISOString().slice(0, 19).replace(/[:T]/g, '-')}`;
  console.log(`Copying the database to ${copy}`);
  aws('rds', 'create-db-snapshot', '--db-instance-identifier', APP, '--db-snapshot-identifier', copy);
  aws('rds', 'wait', 'db-snapshot-available', '--db-snapshot-identifier', copy);
};

const deleteOldCopies = () => {
  const { DBSnapshots } = aws('rds', 'describe-db-snapshots', '--db-instance-identifier', APP, '--snapshot-type', 'manual');
  DBSnapshots.filter(({ DBSnapshotIdentifier: name, SnapshotCreateTime: made }) =>
    name.startsWith('release-') && Date.now() - Date.parse(made) > KEEP_COPIES_MS
  ).forEach(({ DBSnapshotIdentifier: name }) => aws('rds', 'delete-db-snapshot', '--db-snapshot-identifier', name));
};

const registerVersion = () => {
  const { taskDefinition: latest } = aws('ecs', 'describe-task-definition', '--task-definition', APP);
  const { taskDefinitionArn, revision, status, requiresAttributes, compatibilities, registeredAt, registeredBy, ...settings } = latest;
  const next = { ...settings, containerDefinitions: settings.containerDefinitions.map((server) => ({ ...server, image: IMAGE })) };
  return aws('ecs', 'register-task-definition', '--cli-input-json', JSON.stringify(next)).taskDefinition.taskDefinitionArn;
};

const changeServer = async (version) => {
  const [minimumHealthyPercent, maximumPercent] = STOP_FIRST === 'true' ? [0, 100] : [100, 200];
  console.log(`Starting ${version}`);
  aws('ecs', 'update-service', '--cluster', APP, '--service', APP, '--task-definition', version, '--desired-count', '1',
    '--availability-zone-rebalancing', 'DISABLED', '--deployment-configuration', JSON.stringify({
      deploymentCircuitBreaker: { enable: true, rollback: true }, minimumHealthyPercent, maximumPercent
    }));
  await until(() => {
    const { deployments } = aws('ecs', 'describe-services', '--cluster', APP, '--services', APP).services[0];
    const ours = deployments.find(({ taskDefinition }) => taskDefinition === version);
    if (!ours || ours.rolloutState === 'FAILED') {
      throw new Error('The new server did not become healthy, so AWS went back to the old version. The pages were not changed.');
    }
    return deployments.length === 1 && ours.rolloutState === 'COMPLETED';
  }, 'The new server is taking too long. The pages were not changed.');
};

const upload = (name, cacheFor) =>
  aws('s3', 'cp', join(PAGES, name), `s3://${SITE_BUCKET}/${name}`, '--cache-control', cacheFor, '--only-show-errors');

const changePages = () => {
  console.log('Uploading the pages');
  aws('s3', 'cp', join(PAGES, 'assets'), `s3://${SITE_BUCKET}/assets`, '--recursive', '--cache-control',
    'public, max-age=31536000, immutable', '--only-show-errors');
  readdirSync(PAGES).filter((name) => name !== 'assets' && name !== 'index.html').forEach((name) => upload(name, 'no-cache'));
  upload('index.html', 'no-cache');
};

const read = async (path) => {
  try {
    return await (await fetch(SITE_URL + path, { signal: AbortSignal.timeout(40_000) })).text();
  } catch {
    return '';
  }
};

const checkSite = async () => {
  const page = readFileSync(join(PAGES, 'index.html'), 'utf8');
  await until(async () => (await read('/api/health')).includes('"status":"UP"'), `${SITE_URL}/api/health is not up.`);
  await until(async () => (await read('/')) === page, `${SITE_URL} still shows the old page.`);
};

try {
  copyDatabase();
  await changeServer(registerVersion());
  changePages();
  await checkSite();
  deleteOldCopies();
  console.log('Released');
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
}
