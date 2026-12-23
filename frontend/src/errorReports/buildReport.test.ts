import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { AxiosError, AxiosHeaders } from 'axios';
import { z } from 'zod';
import { buildReport, type Where } from './buildReport.ts';

const CHROME = 'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36';
const page = { origin: 'https://app.example.edu', pathname: '/dashboard', userAgent: CHROME, role: 'STUDENT', version: '16a521c' } as const;
const uncaught: Where = { kind: 'uncaught' };
const cancelBooking: Where = { kind: 'request', method: 'POST', url: '/bookings/41/cancel' };

const failure = (name: string, message: string, stack: string) => Object.assign(new Error(message), { name, stack });

const chromeTrace = [
  "TypeError: Cannot read properties of maya@college.edu",
  '    at xY (https://app.example.edu/assets/index-BBSKswfv.js:78:48668)',
  '    at chrome-extension://abcdef/content.js:1:2',
  '    at Object.b (https://app.example.edu/assets/index-BBSKswfv.js:12:9)'
].join('\n');
const firefoxTrace = [
  'xY@https://app.example.edu/assets/index-BBSKswfv.js:78:48668',
  'b@https://app.example.edu/assets/index-BBSKswfv.js:12:9',
  ''
].join('\n');
const crashError = failure('TypeError', 'Cannot read properties of maya@college.edu', chromeTrace);

const refusal = (status?: number) => {
  const config = {
    method: 'post',
    url: '/bookings/41/cancel',
    headers: new AxiosHeaders({ Authorization: 'Bearer secret-token' }),
    data: JSON.stringify({ reason: 'private words', password: 'hunter22' }),
    params: { email: 'maya@college.edu' }
  };
  const response = status === undefined ? undefined
    : { status, statusText: '', headers: {}, config, data: { detail: 'private words' } };
  return new AxiosError('Request failed for maya@college.edu', 'ERR', config, {}, response);
};

const wrongReply = () => {
  const schema = z.array(z.object({ startsAt: z.string(), mentor: z.object({ standing: z.string() }) }));
  const { error } = schema.safeParse([
    { startsAt: 20261223, mentor: { standing: 'maya@college.edu' } },
    { startsAt: 20261224, mentor: { standing: null } }
  ]);
  return error;
};

test('a crash says what broke, where, and in which lines, and nothing of the error message', () => {
  assert.deepEqual(buildReport(crashError, { kind: 'crash', tab: 'student/bookings' }, page), {
    kind: 'CRASH',
    errorType: 'TypeError',
    place: '/dashboard/student/bookings',
    positions: ['index-BBSKswfv.js:78:48668', 'index-BBSKswfv.js:12:9'],
    version: '16a521c',
    browser: 'Chrome 143',
    role: 'STUDENT'
  });
});

test('Firefox traces give the same positions as Chrome ones', () => {
  const inFirefox = buildReport(failure('TypeError', 'x', firefoxTrace), uncaught, page);

  assert.deepEqual(inFirefox?.positions, ['index-BBSKswfv.js:78:48668', 'index-BBSKswfv.js:12:9']);
});

test('a short message does not eat into a trace that leaves it out', () => {
  const inFirefox = failure('Error', 'index', 'f@https://app.example.edu/assets/index-B.js:7:8');

  assert.deepEqual(buildReport(inFirefox, uncaught, page)?.positions, ['index-B.js:7:8']);
});

test('at most ten positions are sent', () => {
  const deep = Array.from({ length: 30 }, (_, i) => `f@https://app.example.edu/assets/index-B.js:1:${i + 1}`).join('\n');

  assert.equal(buildReport(failure('RangeError', 'x', deep), uncaught, page)?.positions?.length, 10);
});

test('the page is named without check-in codes or anything typed after it', () => {
  const placeOn = (pathname: string) => buildReport(crashError, { kind: 'crash' }, { ...page, pathname })?.place;

  assert.equal(placeOn('/check-in/ABC123'), '/check-in');
  assert.equal(placeOn('/reset-password'), '/reset-password');
  assert.equal(placeOn('/'), '/');
  assert.equal(placeOn('/maya@college.edu'), '/');
  assert.equal(placeOn('/MayaMathias'), '/');
});

test('every page the app has can be named', () => {
  const routes = [...readFileSync('src/App.tsx', 'utf8').matchAll(/path="(\/[^"/]*)/g)].map(([, route]) => route ?? '');

  assert.ok(routes.length > 5);
  for (const route of routes) {
    assert.equal(buildReport(crashError, { kind: 'crash' }, { ...page, pathname: route })?.place, route);
  }
});

test('a message that looks like code positions is not mistaken for them', () => {
  const message = 'Bad link https://app.example.edu/assets/maya-mathias.js:1:2\n'
    + '    at f (https://app.example.edu/assets/leo-lee.js:3:4)\n/assets/ana-diaz.js:5:6';
  const inChrome = failure('Error', message, `Error: ${message}\n    at f (https://app.example.edu/assets/index-B.js:7:8)`);
  const messageReplaced = failure('Error', 'changed later',
    'Error: Bad link https://app.example.edu/assets/maya-mathias.js:1:2\n    at https://app.example.edu/assets/index-B.js:7:8');

  assert.deepEqual(buildReport(inChrome, { kind: 'crash' }, page)?.positions, ['index-B.js:7:8']);
  assert.deepEqual(buildReport(messageReplaced, { kind: 'crash' }, page)?.positions, ['index-B.js:7:8']);
});

test('a server error holds only the request pattern and the status', () => {
  assert.deepEqual(buildReport(refusal(503), cancelBooking, page), {
    kind: 'SERVER_ERROR',
    errorType: 'AxiosError',
    place: 'POST /bookings/:id/cancel',
    status: 503,
    version: '16a521c',
    browser: 'Chrome 143',
    role: 'STUDENT'
  });
});

test('request patterns keep names and hide everything else', () => {
  const placeOf = (url: string) => buildReport(refusal(500), { kind: 'request', method: 'GET', url }, page)?.place;

  assert.equal(placeOf('/tasks/category/RESUME_REVIEW'), 'GET /tasks/category/RESUME_REVIEW');
  assert.equal(placeOf('/admin/reports/hours.csv'), 'GET /admin/reports/hours.csv');
  assert.equal(placeOf('/students/maya@college.edu?x=1'), 'GET /students/:id');
});

test('a reply of the wrong shape names the wrong fields once each, never their values', () => {
  assert.deepEqual(buildReport(wrongReply(), { kind: 'request', method: 'GET', url: '/bookings/student' }, page), {
    kind: 'WRONG_REPLY',
    errorType: 'ZodError',
    place: 'GET /bookings/student',
    fields: ['[]/startsAt', '[]/mentor/standing'],
    version: '16a521c',
    browser: 'Chrome 143',
    role: 'STUDENT'
  });
});

test('at most ten wrong fields are sent', () => {
  const names = Array.from({ length: 12 }, (_, i) => `field${i}`);
  const { error } = z.object(Object.fromEntries(names.map((name) => [name, z.string()]))).safeParse({});

  assert.equal(buildReport(error, cancelBooking, page)?.fields?.length, 10);
});

test('refusals the app expects and lost connections are not reported', () => {
  for (const status of [400, 401, 403, 404, 409, 429, undefined]) {
    assert.equal(buildReport(refusal(status), cancelBooking, page), null, `status ${status}`);
  }
});

test('uncaught errors that are not ours, or are failed requests, are not reported', () => {
  for (const address of [
    'chrome-extension://abcdef/content.js',
    'chrome-extension://abcdef/assets/content-Ab12.js',
    'https://cdn.example.com/assets/widget.js'
  ]) {
    assert.equal(buildReport(failure('Error', 'x', `Error: x\n    at f (${address}:1:2)`), uncaught, page), null, address);
    assert.equal(buildReport(failure('Error', 'x', `f@${address}:1:2`), uncaught, page), null, address);
  }
  assert.equal(buildReport('just text', uncaught, page), null);
  assert.equal(buildReport(undefined, uncaught, page), null);
  assert.equal(buildReport(Object.assign(refusal(404), { stack: chromeTrace }), uncaught, page), null);
});

test('a failure to send a report is not reported', () => {
  assert.equal(buildReport(refusal(500), { kind: 'request', method: 'POST', url: '/error-reports' }, page), null);
});

test('a crash with no usable details is still reported', () => {
  const report = buildReport('just text', { kind: 'crash' }, page);

  assert.equal(report?.errorType, 'Error');
  assert.deepEqual(report?.positions, []);
});

test('an error type that is not a plain name is replaced', () => {
  const report = buildReport(failure('maya@college.edu', 'x', chromeTrace), uncaught, page);

  assert.equal(report?.errorType, 'Error');
});

test('browsers are named with their main version only', () => {
  const browserOf = (userAgent: string) => buildReport(crashError, { kind: 'crash' }, { ...page, userAgent })?.browser;

  assert.equal(browserOf(`${CHROME} Edg/143.0.0.0`), 'Edge 143');
  assert.equal(browserOf('Mozilla/5.0 (X11; Linux x86_64; rv:140.0) Gecko/20100101 Firefox/140.0'), 'Firefox 140');
  assert.equal(
    browserOf('Mozilla/5.0 (iPhone; CPU iPhone OS 18_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/26.0 Mobile/15E148 Safari/604.1'),
    'Safari 26'
  );
  assert.equal(
    browserOf('Mozilla/5.0 (iPhone; CPU iPhone OS 18_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) CriOS/143.0.7499.38 Mobile/15E148 Safari/604.1'),
    'Chrome 143'
  );
  assert.equal(browserOf('maya@college.edu'), 'Other');
});
