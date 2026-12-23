import { act, screen, waitFor } from '@testing-library/react';
import { beforeEach, expect, onTestFinished, test } from 'vitest';
import { z } from 'zod';
import { api } from '../api/client.ts';
import { answerDialog, openAppAsStudent, openAppAt, openTab } from '../test/app.tsx';
import { booking, directory, ownStudent } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';
import { startErrorReports } from './errorReports.ts';

const REPORTS = 'POST /error-reports';

beforeEach(() => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /mentors/directory', ok(directory()));
  server.on('GET /bookings/student', ok([]));
  server.on(REPORTS, { status: 202 });
});

const start = () => onTestFinished(startErrorReports(api.postWithoutCookies));

const reports = () => server.requests(REPORTS).map(({ body }) => body);

const ourError = (line: number) =>
  Object.assign(new TypeError('x'), { stack: `f@${window.location.origin}/assets/index-B.js:${line}:1` });

const uncaught = (error: unknown) => window.dispatchEvent(new ErrorEvent('error', { error }));

const unhandledRejection = (reason: unknown) =>
  window.dispatchEvent(Object.assign(new Event('unhandledrejection'), { reason }));

const settle = () => act(() => new Promise((resolve) => setTimeout(resolve, 50)));

test('nothing is sent until reporting is started', async () => {
  server.on('GET /bookings/student', fails(500));
  openAppAsStudent('/profile');
  await screen.findByDisplayValue('Ada');
  unhandledRejection(ourError(1));
  await settle();

  expect(reports()).toEqual([]);
});

test('a load the server fails is reported once, without the login, and the page says what it always did', async () => {
  start();
  server.on('GET /bookings/student', fails(503));
  const user = openAppAsStudent();
  await openTab(user, 'My bookings');
  await user.click(await screen.findByRole('button', { name: 'Try again' }));

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load your bookings");
  await waitFor(() => expect(server.requests('GET /bookings/student').length).toBeGreaterThan(1));
  await settle();
  expect(reports()).toMatchObject([
    { kind: 'SERVER_ERROR', place: 'GET /bookings/student', status: 503, role: 'STUDENT', version: 'unknown' }
  ]);
  expect(server.requests(REPORTS)[0]?.cookies).toBe(false);
});

test('a save the server fails is reported by its pattern, and its message still shows', async () => {
  start();
  server.on('GET /bookings/student', ok([booking]));
  server.on('POST /bookings/9/cancel', fails(500, 'Something broke'));
  const user = openAppAsStudent();
  await openTab(user, 'My bookings');
  await user.click(await screen.findByRole('button', { name: /cancel/i }));
  await answerDialog(user, 'Cancel booking', 'private words');

  expect(await screen.findByText('Something broke')).toBeTruthy();
  await waitFor(() => expect(reports()).toHaveLength(1));
  expect(reports()).toMatchObject([{ kind: 'SERVER_ERROR', place: 'POST /bookings/:id/cancel', status: 500 }]);
  expect(JSON.stringify(reports())).not.toContain('private words');
});

test('a reply of the wrong shape is reported by its field names', async () => {
  start();
  server.on('GET /bookings/student', ok([{ ...booking, startsAt: 20261223 }]));
  const user = openAppAsStudent();
  await openTab(user, 'My bookings');

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load your bookings");
  await waitFor(() => expect(reports()).toHaveLength(1));
  expect(reports()).toMatchObject([{ kind: 'WRONG_REPLY', place: 'GET /bookings/student', fields: ['[]/startsAt'] }]);
});

test('uncaught errors and rejections are reported from pages before login too', async () => {
  start();
  openAppAt('/login');
  uncaught(ourError(1));
  unhandledRejection(ourError(2));

  await waitFor(() => expect(reports()).toHaveLength(2));
  expect(reports()).toMatchObject([
    { kind: 'UNCAUGHT', place: '/login', positions: ['index-B.js:1:1'], role: 'SIGNED_OUT' },
    { kind: 'UNCAUGHT', place: '/login', positions: ['index-B.js:2:1'], role: 'SIGNED_OUT' }
  ]);
});

test('what follows the page in the address is never sent', async () => {
  start();
  openAppAt('/login?email=maya@college.edu#token=SECRET');
  uncaught(ourError(1));

  await waitFor(() => expect(reports()).toHaveLength(1));
  expect(window.location.hash).toBe('#token=SECRET');
  expect(reports()).toMatchObject([{ place: '/login' }]);
  expect(JSON.stringify(reports())).not.toMatch(/maya|SECRET/);
});

test('the same error is sent once, and no more than ten are sent in all', async () => {
  start();
  for (let i = 0; i < 5; i++) uncaught(ourError(1));
  for (let line = 2; line <= 15; line++) uncaught(ourError(line));
  await settle();

  expect(reports()).toHaveLength(10);
});

test('an error already reported as a failed request is not reported again as uncaught', async () => {
  start();
  server.on('GET /bookings/student', ok('nonsense'));
  const error: unknown = await api.get('/bookings/student', z.array(z.string())).catch((reason: unknown) => reason);
  unhandledRejection(Object.assign(error as Error, { stack: ourError(1).stack }));
  await settle();

  expect(reports()).toMatchObject([{ kind: 'WRONG_REPLY' }]);
});

test('a report that cannot be sent is dropped quietly', async () => {
  start();
  server.on(REPORTS, fails(500));
  openAppAsStudent('/profile');
  await screen.findByDisplayValue('Ada');
  const before = document.body.innerHTML;
  uncaught(ourError(1));
  await settle();

  expect(reports()).toHaveLength(1);
  expect(document.body.innerHTML).toBe(before);
});

test('a refused report does not sign anyone out', async () => {
  start();
  server.on(REPORTS, fails(401));
  openAppAsStudent('/profile');
  await screen.findByDisplayValue('Ada');
  uncaught(ourError(1));
  await settle();

  expect(screen.getByText('student@test.example')).toBeTruthy();
});
