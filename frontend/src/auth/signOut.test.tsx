import { act, screen } from '@testing-library/react';
import { expect, test } from 'vitest';
import { clearLogin, saveLogin } from '../api/session.ts';
import { openAppAsStudent, openTab } from '../test/app.tsx';
import { booking, directory, loginAs, ownStudent } from '../test/data.ts';
import { fails, neverReplies, ok, server, type Reply } from '../test/fakeServer.ts';

const someoneElse = loginAs('STUDENT', { userId: 2, email: 'someone.else@test.example' });

const signInAsSomeoneElse = async (user: ReturnType<typeof openAppAsStudent>) => {
  server.on('POST /auth/login', ok(someoneElse));
  server.on('GET /students/profile', neverReplies);
  server.on('GET /bookings/student', neverReplies);
  await user.type(await screen.findByLabelText('Email address'), 'someone.else@test.example');
  await user.type(screen.getByLabelText('Password'), 'not-a-real-password');
  await user.click(screen.getByRole('button', { name: /sign in|log ?in/i }));
  await screen.findByText('someone.else@test.example');
};

const openWithBookings = async () => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /mentors/directory', ok(directory()));
  server.on('GET /bookings/student', ok([booking]));
  const user = openAppAsStudent('/profile');
  await screen.findByDisplayValue('Ada');
  await openTab(user, 'My bookings');
  await screen.findByText('Grace Hopper');
  return user;
};

test('after logging out, the next person never sees the last person’s data', async () => {
  const user = await openWithBookings();
  await user.click(screen.getByRole('button', { name: 'Log out' }));

  await signInAsSomeoneElse(user);
  expect(screen.queryByDisplayValue('Ada')).toBeNull();
  await openTab(user, 'My bookings');
  expect(screen.queryByText('Grace Hopper')).toBeNull();
});

test('an expired session clears loaded data too', async () => {
  const user = await openWithBookings();
  server.on('GET /students/profile', fails(401));
  await openTab(user, 'My profile');

  await signInAsSomeoneElse(user);
  expect(screen.queryByDisplayValue('Ada')).toBeNull();
  await openTab(user, 'My bookings');
  expect(screen.queryByText('Grace Hopper')).toBeNull();
});

test('a login that runs out while the page is open sends the user to sign in again', async () => {
  const user = await openWithBookings();
  saveLogin(loginAs('STUDENT', { lastsSeconds: -1 }));
  server.on('GET /students/profile', fails(401));
  await openTab(user, 'My profile');

  expect(await screen.findByText(/Your session expired/)).toBeTruthy();
  expect(screen.getByRole('button', { name: 'Sign in' })).toBeTruthy();
});

test('a wrong password on the sign-in page is not called an expired session', async () => {
  const user = await openWithBookings();
  await user.click(screen.getByRole('button', { name: 'Log out' }));
  server.on('POST /auth/login', fails(401, 'Invalid email or password'));
  await user.type(await screen.findByLabelText('Email address'), 'student@test.example');
  await user.type(screen.getByLabelText('Password'), 'not-a-real-password');
  await user.click(screen.getByRole('button', { name: 'Sign in' }));

  expect(await screen.findByText('Invalid email or password')).toBeTruthy();
  expect(screen.queryByText(/Your session expired/)).toBeNull();
});

test('too many wrong passwords shows how long to wait, and the form still works afterwards', async () => {
  const user = await openWithBookings();
  await user.click(screen.getByRole('button', { name: 'Log out' }));
  const wait = 'Too many wrong passwords for this email. Try again in 12 minutes, or reset your password.';
  server.on('POST /auth/login', fails(429, wait));
  await user.type(await screen.findByLabelText('Email address'), 'student@test.example');
  await user.type(screen.getByLabelText('Password'), 'not-a-real-password');
  await user.click(screen.getByRole('button', { name: 'Sign in' }));

  await screen.findByText(wait);
  expect(screen.queryByText(/Your session expired/)).toBeNull();

  server.on('POST /auth/login', ok(loginAs('STUDENT')));
  await user.click(screen.getByRole('button', { name: 'Sign in' }));
  await screen.findByRole('link', { name: 'Home' });
});

const changeLoginInAnotherBrowserTab = (change: () => void) =>
  act(() => {
    change();
    window.dispatchEvent(new StorageEvent('storage', { key: 'user' }));
  });

test('signing in as someone else in another browser tab switches this one, with nothing left behind', async () => {
  const user = await openWithBookings();
  server.on('GET /students/profile', ok({ ...ownStudent, firstName: 'Bob' }));
  server.on('GET /bookings/student', ok([]));

  changeLoginInAnotherBrowserTab(() => saveLogin(someoneElse));

  expect(await screen.findByText('someone.else@test.example')).toBeTruthy();
  expect(window.location.pathname).toBe('/home');
  await openTab(user, 'My profile');
  expect(await screen.findByDisplayValue('Bob')).toBeTruthy();
  expect(screen.queryByDisplayValue('Ada')).toBeNull();
  expect(screen.queryByText('Grace Hopper')).toBeNull();
});

test('signing out in another browser tab signs this one out', async () => {
  await openWithBookings();
  changeLoginInAnotherBrowserTab(clearLogin);

  expect(await screen.findByRole('button', { name: 'Sign in' })).toBeTruthy();
});

test('signing in again as the same person in another browser tab keeps unsaved edits here', async () => {
  const user = await openWithBookings();
  await openTab(user, 'My profile');
  await user.type(await screen.findByDisplayValue('Maths'), ' and poetry');

  changeLoginInAnotherBrowserTab(() => saveLogin(loginAs('STUDENT', { lastsSeconds: 7200 })));

  expect(screen.getByDisplayValue('Maths and poetry')).toBeTruthy();
});

test('a late refusal of the previous login does not sign out the next person', async () => {
  const user = await openWithBookings();
  let refuse: (reply: Reply) => void = () => {};
  server.on('GET /students/profile', () => new Promise((resolve) => (refuse = resolve)));
  await openTab(user, 'My profile');
  await user.click(screen.getByRole('button', { name: 'Log out' }));
  await signInAsSomeoneElse(user);

  await act(async () => refuse(fails(401)));

  expect(screen.getByText('someone.else@test.example')).toBeTruthy();
  expect(screen.queryByText(/Your session expired/)).toBeNull();
});
