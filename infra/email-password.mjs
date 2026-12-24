import { execFileSync } from 'node:child_process';
import { createHmac } from 'node:crypto';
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

const aws = (args, input) => execFileSync('aws', [...args, '--region', REGION], { encoding: 'utf8', input });

const store = (name, value) => aws(['ssm', 'put-parameter', '--cli-input-json', 'file:///dev/stdin'],
  JSON.stringify({ Name: `/taskmentor/${name}`, Type: 'SecureString', Value: value, Overwrite: true }));

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const key = JSON.parse(aws(['iam', 'create-access-key', '--user-name', 'taskmentor-email', '--output', 'json'])).AccessKey;
  store('email-username', key.AccessKeyId);
  store('email-password', smtpPassword(key.SecretAccessKey, REGION));
  console.log('Saved. The server uses it from the next release.');
}
