import { execFileSync } from 'node:child_process';
import { createHmac } from 'node:crypto';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { pathToFileURL } from 'node:url';

const REGION = 'us-west-2';

// https://docs.aws.amazon.com/ses/latest/dg/smtp-credentials.html
export const smtpPassword = (secretKey, region) => {
  const signed = ['11111111', region, 'ses', 'aws4_request', 'SendRawEmail'].reduce(
    (key, message) => createHmac('sha256', key).update(message).digest(),
    `AWS4${secretKey}`
  );
  return Buffer.concat([Buffer.from([4]), signed]).toString('base64');
};

const aws = (...args) => execFileSync('aws', [...args, '--region', REGION, '--output', 'json'], { encoding: 'utf8' });

const store = (name, value) => {
  const folder = mkdtempSync(join(tmpdir(), 'email-password-'));
  const file = join(folder, 'parameter.json');
  try {
    writeFileSync(file, JSON.stringify({ Name: `/taskmentor/${name}`, Type: 'SecureString', Value: value, Overwrite: true }), { mode: 0o600 });
    aws('ssm', 'put-parameter', '--cli-input-json', `file://${file}`);
  } finally {
    rmSync(folder, { recursive: true });
  }
};

if (import.meta.url === pathToFileURL(process.argv[1] ?? '').href) {
  const user = ['--user-name', 'taskmentor-email'];
  const { AccessKeyId, SecretAccessKey } = JSON.parse(aws('iam', 'create-access-key', ...user)).AccessKey;
  try {
    store('email-username', AccessKeyId);
    store('email-password', smtpPassword(SecretAccessKey, REGION));
    console.log('Saved. The server uses it from the next release.');
  } catch {
    aws('iam', 'delete-access-key', ...user, '--access-key-id', AccessKeyId);
    console.error('Could not save the password, so the new key was removed. Nothing changed.');
    process.exitCode = 1;
  }
}
