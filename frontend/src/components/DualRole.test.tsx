import { act, cleanup, screen } from '@testing-library/react';
import { saveLogin } from '../api/session.ts';
import { beforeEach, expect, test } from 'vitest';
import { openAppAsStudent, openAppAt, openTab } from '../test/app.tsx';
import { approvedMentor, loginAs, mentor, ownStudent } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const BOTH = ['STUDENT' as const, 'MENTOR' as const];
const leo = { ...loginAs('MENTOR', { userId: 30 }), roles: BOTH };
const ana = { ...loginAs('MENTOR', { userId: 31, email: 'ana@test.example' }), roles: BOTH };

const waitingPeer = { ...approvedMentor, standing: 'STUDENT', major: 'Maths', gradYear: 2027, roleTitle: null,
  company: null, approvalStatus: 'WAITING' };

beforeEach(() => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /bookings/mentor', ok([]));
  server.on('GET /mentors/search', ok([]));
});

const side = (name: string) => screen.getByRole('button', { name });

test('someone with both roles can switch sides, and nobody else sees the switch', async () => {
  const user = openAppAt('/dashboard', leo);
  expect(await screen.findByRole('link', { name: 'Home' })).toBeTruthy();
  expect(side('Student').getAttribute('aria-pressed')).toBe('true');

  await user.click(side('Mentor'));
  expect(await screen.findByRole('link', { name: 'Today' })).toBeTruthy();
  expect(screen.getByRole('link', { name: 'Schedule' })).toBeTruthy();
});

test('a student with one role gets no switch', async () => {
  openAppAsStudent();
  await screen.findByRole('link', { name: 'Home' });
  expect(screen.queryByRole('button', { name: 'Mentor' })).toBeNull();
});

test('the side used last is remembered for that account only, even after signing out', async () => {
  const user = openAppAt('/dashboard', leo);
  await user.click(await screen.findByRole('button', { name: 'Mentor' }));
  await screen.findByRole('link', { name: 'Today' });
  await user.click(screen.getByRole('button', { name: 'Log out' }));
  cleanup();

  openAppAt('/dashboard', leo);
  expect(await screen.findByRole('link', { name: 'Today' })).toBeTruthy();
  cleanup();

  openAppAt('/dashboard', ana);
  expect(await screen.findByRole('link', { name: 'Home' })).toBeTruthy();
});

test('another account signing in from a different tab opens on Student, not the old account\'s side', async () => {
  const user = openAppAt('/dashboard', leo);
  await user.click(await screen.findByRole('button', { name: 'Mentor' }));
  await screen.findByRole('link', { name: 'Today' });

  act(() => {
    saveLogin(ana);
    window.dispatchEvent(new StorageEvent('storage', { key: 'user' }));
  });

  expect(await screen.findByRole('link', { name: 'Home' })).toBeTruthy();
  expect(screen.getByText('ana@test.example')).toBeTruthy();
});

test('a student applies as a peer from their student side, then sees their mentor side waiting', async () => {
  const applied = waitingPeer;
  server.on('GET /mentors/profile', fails(404));
  server.on('PUT /mentors/profile', () => {
    server.on('GET /mentors/profile', ok(applied));
    return ok(applied);
  });
  const user = openAppAsStudent('/profile');
  await user.click(await screen.findByRole('button', { name: 'Become a tutor' }));
  expect(screen.queryByLabelText('I am a *')).toBeNull();
  expect(screen.getByText(/You apply as a student, shown to others as a Peer/)).toBeTruthy();
  await user.type(screen.getByLabelText('First Name *'), 'Ada');
  await user.type(screen.getByLabelText('Last Name *'), 'Lovelace');
  await user.type(screen.getByLabelText('Major *'), 'Maths');
  await user.type(screen.getByLabelText('Graduation year *'), '2027');
  await user.click(screen.getByRole('button', { name: 'Apply to tutor' }));

  expect(await screen.findByRole('link', { name: 'Today' })).toBeTruthy();
  expect(await screen.findByText(/Waiting for approval/)).toBeTruthy();
  expect(server.requests('PUT /mentors/profile')[0]?.body).toMatchObject({ standing: 'STUDENT', major: 'Maths' });
  await user.click(screen.getByRole('button', { name: 'Student' }));
  expect(await screen.findByRole('link', { name: 'Home' })).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Become a tutor' })).toBeNull();
});

test('a student tutor does not see their own card when finding mentors', async () => {
  const self = { ...mentor, mentorId: 9, userId: leo.userId, firstName: 'Leo', lastName: 'Self' };
  server.on('GET /mentors/search', ok([self, mentor]));
  const user = openAppAt('/dashboard', leo);
  await openTab(user, 'Find a tutor');

  expect(await screen.findByText('Grace Hopper')).toBeTruthy();
  expect(screen.queryByText('Leo Self')).toBeNull();
});

test('a waiting student tutor is not offered a standing they cannot have', async () => {
  server.on('GET /mentors/profile', ok(waitingPeer));
  const user = openAppAt('/dashboard', leo);
  await user.click(await screen.findByRole('button', { name: 'Mentor' }));
  await openTab(user, 'My profile');

  expect(await screen.findByDisplayValue('Maths')).toBeTruthy();
  expect(screen.queryByLabelText('I am a *')).toBeNull();
  expect(screen.getByText(/shown to others as a Peer/)).toBeTruthy();
});

test('a device whose saved login is out of date opens the mentor side instead of a blank application', async () => {
  const user = openAppAsStudent('/profile');
  await user.click(await screen.findByRole('button', { name: 'Become a tutor' }));

  expect(await screen.findByRole('link', { name: 'Today' })).toBeTruthy();
  expect(await screen.findByDisplayValue('Grace')).toBeTruthy();
  expect(server.requests('PUT /mentors/profile')).toHaveLength(0);
  expect(screen.getByRole('button', { name: 'Student' })).toBeTruthy();
});
