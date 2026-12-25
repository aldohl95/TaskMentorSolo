import { cleanup, screen } from '@testing-library/react';
import { expect, test } from 'vitest';
import { readLogin } from '../api/session.ts';
import { openAppAt } from '../test/app.tsx';
import { directory, loginAs } from '../test/data.ts';
import { fails, server } from '../test/fakeServer.ts';

const accepted = { status: 202 };

test('Login links to a page that asks for an email and says a link was sent if the account exists', async () => {
  server.on('POST /auth/forgot-password', accepted);
  const user = openAppAt('/login');

  await user.click(await screen.findByRole('link', { name: 'Forgot password?' }));
  await user.type(await screen.findByLabelText('Email address'), 'maya@college.edu');
  await user.click(screen.getByRole('button', { name: 'Send reset link' }));

  await screen.findByText("If an account exists for that email, we've sent a link.");
  expect(server.requests('POST /auth/forgot-password').map((request) => request.body)).toEqual([
    { email: 'maya@college.edu' }
  ]);
});

const fillIn = async (user: ReturnType<typeof openAppAt>, password: string, again = password) => {
  await user.clear(await screen.findByLabelText('New password'));
  await user.type(screen.getByLabelText('New password'), password);
  await user.clear(screen.getByLabelText('Confirm new password'));
  await user.type(screen.getByLabelText('Confirm new password'), again);
  await user.click(screen.getByRole('button', { name: 'Set new password' }));
};

test('the reset page takes the token out of the address bar, checks the password, and sends you to sign in', async () => {
  server.on('POST /auth/reset-password', { status: 204 });
  const user = openAppAt('/reset-password#token=abc123');
  await screen.findByLabelText('New password');
  expect(window.location.hash).toBe('');

  await fillIn(user, 'a-new-password', 'a-different-one');
  await screen.findByText('Passwords do not match');
  await fillIn(user, 'short');
  await screen.findByText('Password must be at least 12 characters');
  expect(server.requests('POST /auth/reset-password')).toEqual([]);

  await fillIn(user, 'a-new-password');

  await screen.findByText('Password changed, please log in.');
  expect(window.location.pathname).toBe('/login');
  expect(server.requests('POST /auth/reset-password').map((request) => request.body)).toEqual([
    { token: 'abc123', password: 'a-new-password' }
  ]);
});

test('a refused link says so and offers a new one', async () => {
  server.on('POST /auth/reset-password', fails(400, 'This link has expired or was already used.'));
  const user = openAppAt('/reset-password#token=used-up');

  await fillIn(user, 'a-new-password');

  await screen.findByText('This link has expired or was already used.');
  await user.click(screen.getByRole('link', { name: 'Ask for a new link' }));
  await screen.findByRole('button', { name: 'Send reset link' });
});

test('a password the server refuses shows its rule, not an offer of a new link', async () => {
  server.on('POST /auth/reset-password', {
    status: 400,
    body: { status: 400, detail: 'Validation failed', errors: { password: 'Password must be at most 72 characters' } }
  });
  const user = openAppAt('/reset-password#token=abc123');

  await fillIn(user, 'x'.repeat(73));

  await screen.findByText('Password must be at most 72 characters');
  expect(screen.queryByRole('link', { name: 'Ask for a new link' })).toBeNull();
});

test('someone signed in can still use a reset link, and is signed out afterwards', async () => {
  server.on('POST /auth/reset-password', { status: 204 });
  const user = openAppAt('/reset-password#token=abc123', loginAs('STUDENT'));

  await fillIn(user, 'a-new-password');

  await screen.findByText('Password changed, please log in.');
  expect(readLogin()).toBeNull();
});

test('someone signed in who opens the forgot-password page goes to their dashboard', async () => {
  server.on('GET /students/profile', fails(404));
  server.on('GET /mentors/directory', { status: 200, body: directory() });
  server.on('GET /bookings/student', { status: 200, body: [] });
  openAppAt('/forgot-password', loginAs('STUDENT'));

  await screen.findByRole('button', { name: 'Log out' });
  expect(window.location.pathname).toBe('/home');
});

test('a link with no token says so at once and offers a new one', async () => {
  const user = openAppAt('/reset-password');

  await screen.findByText('This link has expired or was already used.');
  expect(screen.queryByLabelText('New password')).toBeNull();
  await user.click(screen.getByRole('link', { name: 'Ask for a new link' }));
  await screen.findByRole('button', { name: 'Send reset link' });
});

test('a token the server refuses as a field is treated as a refused link', async () => {
  server.on('POST /auth/reset-password', {
    status: 400,
    body: { status: 400, detail: 'Validation failed', errors: { token: "The link's token must be at most 100 characters" } }
  });
  const user = openAppAt('/reset-password#token=' + 'x'.repeat(101));

  await fillIn(user, 'a-new-password');

  await screen.findByText('This link has expired or was already used.');
  expect(screen.getByRole('link', { name: 'Ask for a new link' })).toBeTruthy();
});

test('reloading the login page after a reset does not show the message again', async () => {
  server.on('POST /auth/reset-password', { status: 204 });
  const user = openAppAt('/reset-password#token=abc123');
  await fillIn(user, 'a-new-password');
  await screen.findByText('Password changed, please log in.');

  cleanup();
  openAppAt(window.location.pathname + window.location.search);

  await screen.findByRole('button', { name: 'Sign in' });
  expect(screen.queryByText('Password changed, please log in.')).toBeNull();
});
