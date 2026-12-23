import { act, cleanup, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import type { AuthResponse } from '../api/schemas.ts';
import { openAppAt, openTab } from '../test/app.tsx';
import { approvedMentor, booking, directory, loginAs, mentor, ownStudent, waitingMentor } from '../test/data.ts';
import { ok, server, type Reply } from '../test/fakeServer.ts';

const maya = loginAs('STUDENT', { userId: 30 });
const mia = loginAs('MENTOR', { userId: 20 });
const leo: AuthResponse = { ...loginAs('MENTOR', { userId: 31 }), roles: ['STUDENT', 'MENTOR'] };
const admin = loginAs('ADMIN', { userId: 1 });
const people = { student: maya, mentor: mia, admin };

beforeEach(() => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /mentors/directory', ok(directory(mentor)));
  server.on('GET /bookings/student', ok([]));
});

const current = async (name: string) => {
  const menu = await screen.findByRole('navigation', { name: 'Main' });
  await waitFor(() =>
    expect(within(menu).getByRole('link', { name }).getAttribute('aria-current')).toBe('page')
  );
};

const signIn = async (user: ReturnType<typeof openAppAt>, as: AuthResponse) => {
  server.on('POST /auth/login', ok(as));
  await user.type(await screen.findByLabelText('Email address'), as.email);
  await user.type(screen.getByLabelText('Password'), 'secret-pass');
  await user.click(screen.getByRole('button', { name: 'Sign in' }));
};

test.each([
  ['student', '/home', 'Home', 'Nothing booked yet'],
  ['student', '/find', 'Find a tutor', 'Who can help you?'],
  ['student', '/bookings', 'My bookings', 'My bookings'],
  ['mentor', '/mentor/today', 'Today', 'No sessions coming up'],
  ['mentor', '/mentor/schedule', 'Schedule', / to /],
  ['mentor', '/mentor/courses', 'Courses and topics', 'Courses and topics'],
  ['mentor', '/mentor/hours', 'Hours', 'Hours'],
  ['admin', '/admin/mentors', 'Mentors', 'Mentors'],
  ['admin', '/admin/courses', 'Courses', 'Courses'],
  ['admin', '/admin/hours', 'Hours', 'Hours to settle'],
  ['admin', '/admin/reports', 'Reports', 'Tutoring hours'],
  ['admin', '/admin/students', 'Students', 'Find a student']
] as const)('for the %s the address %s opens %s and marks it in the menu', async (who, address, name, heading) => {
  openAppAt(address, people[who]);
  await current(name);
  expect(await screen.findByRole('heading', { level: 1, name: heading })).toBeTruthy();
  expect(window.location.pathname).toBe(address);
});

test.each([
  ['student', '/profile'],
  ['mentor', '/mentor/profile']
] as const)('for the %s the profile is at %s, opened from the corner', async (who, address) => {
  const user = openAppAt('/dashboard', people[who]);
  await user.click(await screen.findByRole('link', { name: 'My profile' }));
  expect(window.location.pathname).toBe(address);
  expect(await screen.findByRole('heading', { name: 'My Profile' })).toBeTruthy();
});

test('the back button returns to the page before', async () => {
  const user = openAppAt('/home', maya);
  await openTab(user, 'Find a tutor');
  await openTab(user, 'My bookings');
  window.history.back();
  await current('Find a tutor');
});

test.each([
  ['student', '/dashboard', '/home'],
  ['mentor', '/dashboard', '/mentor/today'],
  ['admin', '/dashboard', '/admin/mentors'],
  ['student', '/', '/home'],
  ['student', '/no-such-page', '/home'],
  ['student', '/login', '/home']
] as const)('for the %s the address %s leads to the start page %s', async (who, from, start) => {
  openAppAt(from, people[who]);
  await waitFor(() => expect(window.location.pathname).toBe(start));
});

test.each([
  ['student', '/mentor/schedule', '/home', 'GET /availability/slots'],
  ['student', '/admin/mentors', '/home', 'GET /admin/mentors'],
  ['mentor', '/find', '/mentor/today', 'GET /mentors/directory'],
  ['admin', '/mentor/hours', '/admin/mentors', 'GET /availability/hours']
] as const)('for the %s the address %s belongs to someone else, so it opens %s without asking for %s', async (who, from, start, route) => {
  openAppAt(from, people[who]);
  await waitFor(() => expect(window.location.pathname).toBe(start));
  await screen.findByRole('navigation', { name: 'Main' });
  expect(server.requests(route)).toHaveLength(0);
});

test('a page opened while logged out is reached after signing in', async () => {
  const user = openAppAt('/bookings');
  await signIn(user, maya);
  await current('My bookings');
});

test('the next person to sign in starts on their own page, not where the last person was', async () => {
  const user = openAppAt('/mentor/hours', leo);
  await user.click(await screen.findByRole('button', { name: 'Log out' }));
  await signIn(user, { ...leo, userId: loginAs('MENTOR', { userId: 77 }).userId });
  await waitFor(() => expect(window.location.pathname).toBe('/home'));
});

test('someone whose login ran out returns to the page they were on', async () => {
  server.on('GET /mentors/directory', { status: 401, body: { status: 401, detail: 'Expired' } });
  server.on('GET /bookings/student', { status: 401, body: { status: 401, detail: 'Expired' } });
  const user = openAppAt('/bookings', maya);
  await screen.findByText('Your session expired. Please sign in again.');
  server.on('GET /bookings/student', ok([]));
  await signIn(user, maya);
  await current('My bookings');
});

test('an address made to look like another site is never followed after signing in', async () => {
  const user = openAppAt('/.//evil.example/bookings');
  await signIn(user, maya);
  await waitFor(() => expect(window.location.pathname).toBe('/home'));
  expect(window.location.host).toBe('localhost:3000');
});

test('someone with both roles starts on the side they used last', async () => {
  const user = openAppAt('/home', leo);
  await user.click(await screen.findByRole('button', { name: 'Mentor' }));
  await current('Today');
  cleanup();
  openAppAt('/dashboard', leo);
  await current('Today');
});

test('opening a link to a page counts as using that side', async () => {
  openAppAt('/mentor/courses', leo);
  await current('Courses and topics');
  cleanup();
  openAppAt('/dashboard', leo);
  await current('Today');
});

test('a waiting check-in code decides the start page, even for someone who last used the mentor side', async () => {
  localStorage.setItem('side', JSON.stringify({ userId: 31, side: 'MENTOR' }));
  sessionStorage.setItem('checkInCode', 'K7MQ2XPA');
  openAppAt('/dashboard', leo);
  await current('My bookings');
});

test('a message belongs to its page: it goes when you leave, and does not come back', async () => {
  server.on('PUT /students/profile', ok(ownStudent));
  const user = openAppAt('/profile', maya);
  await user.click(await screen.findByRole('button', { name: 'Save Profile' }));
  await screen.findByText('Profile updated successfully!');
  await openTab(user, 'Find a tutor');
  expect(screen.queryByText('Profile updated successfully!')).toBeNull();
  await openTab(user, 'My profile');
  expect(screen.queryByText('Profile updated successfully!')).toBeNull();
});

test('a save that finishes after you left tells you on its own page, not on the one you are reading', async () => {
  let finish: (reply: Reply) => void = () => {};
  server.on('PUT /students/profile', () => new Promise((resolve) => (finish = resolve)));
  const user = openAppAt('/profile', maya);
  await user.click(await screen.findByRole('button', { name: 'Save Profile' }));
  await openTab(user, 'Find a tutor');
  await act(async () => finish(ok(ownStudent)));
  expect(screen.queryByText('Profile updated successfully!')).toBeNull();
  await openTab(user, 'My profile');
  expect(await screen.findByText('Profile updated successfully!')).toBeTruthy();
});

test.each([
  ['student', '/profile'],
  ['mentor', '/mentor/profile']
] as const)('the %s profile page has its own way to log out, for phones', async (who, address) => {
  const user = openAppAt(address, people[who]);
  await user.click(await screen.findByRole('button', { name: 'Log out of this device' }));
  await screen.findByRole('heading', { name: 'Welcome back' });
});

test('messages for two pages wait for their own page, and neither replaces the other', async () => {
  let refuse: (reply: Reply) => void = () => {};
  server.on('PUT /students/profile', () => new Promise((resolve) => (refuse = resolve)));
  server.on('POST /check-ins', { status: 409, body: { status: 409, detail: 'Wrong code' } });
  const user = openAppAt('/profile', maya);
  await user.click(await screen.findByRole('button', { name: 'Save Profile' }));
  await openTab(user, 'My bookings');
  await user.type(await screen.findByLabelText('Check-in code'), 'K7MQ2XPA');
  await user.click(screen.getByRole('button', { name: 'Check in' }));
  await screen.findByText('Wrong code');
  await act(async () => refuse({ status: 400, body: { status: 400, detail: 'That college ID is taken' } }));
  expect(screen.getByText('Wrong code')).toBeTruthy();

  await openTab(user, 'Find a tutor');
  await openTab(user, 'My profile');
  expect(await screen.findByText('That college ID is taken')).toBeTruthy();
});

test('"Your email is verified" is said once, not again after switching sides', async () => {
  window.history.replaceState({ usr: { emailVerified: 'VERIFIED' } }, '', '/home');
  const user = openAppAt('/home', leo);
  await screen.findByText('Your email is verified');
  await user.click(screen.getByRole('button', { name: 'Mentor' }));
  await user.click(await screen.findByRole('button', { name: 'Student' }));
  await current('Home');
  expect(screen.queryByText('Your email is verified')).toBeNull();
});

test('a mentor’s photo link is only loaded in Find a tutor, never on an admin’s or student’s other pages', async () => {
  const photoUrl = 'https://elsewhere.example/photo.jpg';
  const photos = () => document.querySelectorAll('img').length;
  server.on('GET /admin/mentors', ok([{ ...waitingMentor, photoUrl }]));
  openAppAt('/admin/mentors', admin);
  await screen.findByText('Grace Hopper');
  expect(photos()).toBe(0);
  cleanup();

  server.on('GET /bookings/student', ok([{ ...booking, mentor: { ...mentor, photoUrl } }]));
  server.on('GET /mentors/directory', ok(directory({ ...mentor, photoUrl })));
  const user = openAppAt('/bookings', maya);
  await screen.findByText('Grace Hopper');
  expect(photos()).toBe(0);
  await openTab(user, 'Find a tutor');
  await screen.findByRole('button', { name: /^See times/ });
  expect(photos()).toBe(1);
});
