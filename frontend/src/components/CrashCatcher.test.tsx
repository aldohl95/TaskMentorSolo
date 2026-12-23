import { screen, waitFor } from '@testing-library/react';
import { beforeEach, expect, onTestFinished, test, vi } from 'vitest';
import { api } from '../api/client.ts';
import { startErrorReports } from '../errorReports/errorReports.ts';
import { makeTimeSkippable, openAppAsMentor, openAppAsStudent, openAppAt, openTab, skipMinutes } from '../test/app.tsx';
import { approvedMentor, booking, mentor, ownStudent } from '../test/data.ts';
import { neverReplies, ok, server } from '../test/fakeServer.ts';

vi.mock('../pages/ForgotPassword', () => ({
  default: () => {
    throw new Error('This page always breaks');
  }
}));

const MESSAGE = 'Something went wrong on this page. Try again, or reload if it keeps happening.';
const impossibleDate = { ...booking, startsAt: '2099-13-45T10:00:00-08:00' };

beforeEach(() => {
  vi.spyOn(console, 'error').mockImplementation(() => {});
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /mentors/search', ok([mentor]));
  server.on('GET /bookings/student', ok([impossibleDate]));
  server.on('POST /error-reports', { status: 202 });
});

const tryAgain = () => screen.getByRole('button', { name: 'Try again' });

test('a tab that breaks says so, and the header and other tabs still work', async () => {
  const user = openAppAsStudent();
  expect(await screen.findByDisplayValue('Ada')).toBeTruthy();

  await openTab(user, 'My Bookings');
  expect((await screen.findByRole('alert')).textContent).toContain(MESSAGE);
  expect(screen.getByRole('button', { name: 'Logout' })).toBeTruthy();

  await openTab(user, 'Find Mentors');
  expect(await screen.findByText(/Grace/)).toBeTruthy();
  expect(screen.queryByRole('alert')).toBeNull();
});

test('trying again loads fresh data, and keeps what was typed in another tab', async () => {
  const user = openAppAsStudent();
  await user.type(await screen.findByDisplayValue('Maths'), ' and poetry');
  await openTab(user, 'My Bookings');
  await screen.findByRole('alert');

  server.on('GET /bookings/student', ok([booking]));
  await user.click(tryAgain());

  expect(await screen.findByText('Grace Hopper')).toBeTruthy();
  expect(screen.queryByRole('alert')).toBeNull();
  await openTab(user, 'My Profile');
  expect(await screen.findByDisplayValue('Maths and poetry')).toBeTruthy();
});

test('if it is still broken after trying again, the message comes back', async () => {
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');
  await screen.findByRole('alert');
  const before = server.requests('GET /bookings/student').length;

  await user.click(tryAgain());

  await waitFor(() => expect(server.requests('GET /bookings/student').length).toBeGreaterThan(before));
  await waitFor(() => expect(tryAgain().hasAttribute('disabled')).toBe(false));
  expect(screen.getByRole('alert').textContent).toContain(MESSAGE);
});

test('while the fresh data loads, trying again cannot be pressed twice', async () => {
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');
  await screen.findByRole('alert');
  server.on('GET /bookings/student', neverReplies);

  await user.click(tryAgain());

  expect(tryAgain().hasAttribute('disabled')).toBe(true);
});

test('trying again waits only five seconds for data that never comes', async () => {
  makeTimeSkippable();
  const user = openAppAsStudent();
  await openTab(user, 'Find Mentors');
  await screen.findByText(/Grace/);
  await openTab(user, 'My Bookings');
  await screen.findByRole('alert');
  server.on('GET /bookings/student', ok([booking]));
  server.on('GET /mentors/search', neverReplies);

  await user.click(tryAgain());
  await skipMinutes(4 / 60);
  expect(tryAgain().hasAttribute('disabled')).toBe(true);
  await skipMinutes(2 / 60);

  expect(await screen.findByText('When:')).toBeTruthy();
  expect(screen.queryByRole('alert')).toBeNull();
});

test('a page that breaks outside the tabs offers a reload instead of going blank', async () => {
  openAppAt('/forgot-password');

  expect((await screen.findByRole('alert')).textContent).toContain(MESSAGE);
  expect(screen.getByRole('button', { name: 'Reload' })).toBeTruthy();
});

test('a crash on the mentor side says so', async () => {
  onTestFinished(startErrorReports(api.postWithoutCookies));
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /bookings/mentor', ok([impossibleDate]));
  server.on('GET /availability/slots', ok([]));
  server.on('GET /mentors/courses', ok([]));
  const user = openAppAsMentor();
  await openTab(user, 'Bookings');
  await screen.findByText(MESSAGE);

  await waitFor(() =>
    expect(server.requests('POST /error-reports').map(({ body }) => body)).toContainEqual(
      expect.objectContaining({ kind: 'CRASH', place: '/dashboard/mentor/bookings' })
    )
  );
});

test('each crash is reported with its page and tab', async () => {
  onTestFinished(startErrorReports(api.postWithoutCookies));
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');
  await screen.findByRole('alert');

  await waitFor(() => expect(server.requests('POST /error-reports')).toHaveLength(1));
  expect(server.requests('POST /error-reports')[0]?.body).toMatchObject({
    kind: 'CRASH',
    errorType: 'RangeError',
    place: '/dashboard/student/bookings'
  });
});
