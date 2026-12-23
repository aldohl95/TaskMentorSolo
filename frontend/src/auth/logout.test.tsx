import { act, screen, waitFor } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { readLogin } from '../api/session.ts';
import { openAppAsStudent, openAppAt } from '../test/app.tsx';
import { directory, loginAs, ownStudent } from '../test/data.ts';
import { fails, neverReplies, ok, server, type Reply } from '../test/fakeServer.ts';

const LOGOUT = 'POST /auth/logout';
const FAILED = "Couldn't log you out. Check your connection and try again.";

beforeEach(() => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /mentors/directory', ok(directory()));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /auth/email-verification', ok({ verified: false }));
});

const noConnection = () => Promise.reject(new Error('Network Error'));

const button = (name: string) => screen.findByRole('button', { name });

test('logging in keeps no token in the browser, even if a reply holds one', async () => {
  const token = 'header.payload.signature';
  server.on('POST /auth/login', ok({ ...loginAs('STUDENT'), token }));
  const user = openAppAt('/login');
  await user.type(await screen.findByLabelText('Email address'), 'student@test.example');
  await user.type(screen.getByLabelText('Password'), 'not-a-real-password');
  await user.click(screen.getByRole('button', { name: 'Sign in' }));
  await screen.findByRole('link', { name: 'Home' });

  expect(readLogin()?.email).toBe('student@test.example');
  expect(JSON.stringify({ ...localStorage })).not.toContain(token);
});

test('logging out waits for the server, and a second click sends nothing more', async () => {
  let reply: (reply: Reply) => void = () => {};
  server.on(LOGOUT, () => new Promise((resolve) => (reply = resolve)));
  const user = openAppAsStudent();
  await user.click(await button('Log out'));
  await user.click(await button('Log out'));

  expect((await button('Log out')).hasAttribute('disabled')).toBe(true);
  expect(server.requests(LOGOUT)).toHaveLength(1);
  expect(readLogin()).not.toBeNull();

  await act(async () => reply({ status: 204 }));
  expect(await button('Sign in')).toBeTruthy();
  expect(readLogin()).toBeNull();
});

test('if logging out fails, the user stays logged in, is told, and can try again', async () => {
  const user = openAppAsStudent('/profile');
  await screen.findByDisplayValue('Ada');
  for (const failure of [noConnection, fails(500)]) {
    server.on(LOGOUT, failure);
    await user.click(await button('Log out'));

    expect((await screen.findByRole('alert')).textContent).toBe(FAILED);
    expect(readLogin()).not.toBeNull();
    expect(screen.getByDisplayValue('Ada')).toBeTruthy();
  }

  let reply: (reply: Reply) => void = () => {};
  server.on(LOGOUT, () => new Promise((resolve) => (reply = resolve)));
  await user.click(await button('Log out'));
  expect(screen.queryByRole('alert')).toBeNull();

  await act(async () => reply({ status: 204 }));
  expect(await button('Sign in')).toBeTruthy();
  expect(readLogin()).toBeNull();
});

test('while one logout button waits, the other cannot send a second logout', async () => {
  server.on(LOGOUT, neverReplies);
  const user = openAppAt('/dashboard', loginAs('STUDENT', { emailVerified: false }));
  await user.click(await button('Log out'));
  await user.click(await button('Wrong address? Log out and sign up again'));

  expect(server.requests(LOGOUT)).toHaveLength(1);
});

test('every other logout button also asks the server and says when it fails', async () => {
  server.on(LOGOUT, noConnection);
  const unverified = loginAs('STUDENT', { emailVerified: false });

  const user = openAppAt('/dashboard', unverified);
  for (const name of ['Log out', 'Wrong address? Log out and sign up again']) {
    await user.click(await button(name));
    await waitFor(() => expect(screen.getAllByText(FAILED).length).toBeGreaterThan(0));
    expect(window.location.pathname).toBe('/dashboard');
  }
  expect(screen.getAllByText(FAILED)).toHaveLength(2);
  expect(server.requests(LOGOUT)).toHaveLength(2);
});

test('the logout button for a link to another account says when it fails', async () => {
  server.on(LOGOUT, noConnection);
  server.on('POST /auth/verify-email', fails(409, 'This link is for a different account.'));
  const user = openAppAt('/verify-email#token=anas-link', loginAs('STUDENT', { emailVerified: false }));
  await user.click(await button('Log out'));

  expect(await screen.findByText(FAILED)).toBeTruthy();
  expect(readLogin()).not.toBeNull();
});

test('a password reset forgets the login here without asking the server to log out', async () => {
  server.on('POST /auth/reset-password', { status: 204 });
  const user = openAppAt('/reset-password#token=abc123', loginAs('STUDENT'));
  await user.type(await screen.findByLabelText('New password'), 'a-new-password');
  await user.type(screen.getByLabelText('Confirm new password'), 'a-new-password');
  await user.click(screen.getByRole('button', { name: /password/i }));

  await screen.findByText('Password changed, please log in.');
  expect(readLogin()).toBeNull();
  expect(server.requests(LOGOUT)).toHaveLength(0);
});
