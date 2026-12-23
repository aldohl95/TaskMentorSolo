import { screen, waitFor, within } from '@testing-library/react';
import { beforeEach, expect, test, vi } from 'vitest';
import { openAppAsStudent, openTab } from '../test/app.tsx';
import { booking, cancelledBooking, directory, mentor, ownStudent } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const at = (now: string) => vi.useFakeTimers({ shouldAdvanceTime: true, now: new Date(now) });

const waiting = { attendanceId: 70, slotId: 8, startsAt: '2099-02-26T10:00:00-08:00', endsAt: '2099-02-26T10:30:00-08:00',
  mentorName: 'Grace Hopper', minutes: 25, source: 'BOOKING', status: 'WAITING', waitingForAdmin: false, reason: null };

beforeEach(() => {
  at('2099-03-01T12:00:00-08:00');
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /mentors/directory', ok(directory(mentor)));
});

const home = () => screen.findByRole('main');

test('Home shows the next booked session and the last moment to cancel, skipping cancelled ones', async () => {
  const later = { ...booking, bookingId: 11, startsAt: '2099-03-05T09:00:00-08:00', endsAt: '2099-03-05T09:30:00-08:00' };
  const sooner = { ...cancelledBooking('MENTOR'), bookingId: 12, startsAt: '2099-03-01T15:00:00-08:00',
    endsAt: '2099-03-01T15:30:00-08:00' };
  server.on('GET /bookings/student', ok([later, sooner, { ...booking, cancelUntil: '2099-03-02T08:00:00-08:00' }]));
  openAppAsStudent();

  expect(await screen.findByRole('heading', { name: 'Your next session is tomorrow' })).toBeTruthy();
  const next = within(screen.getByRole('region', { name: 'Next session' }));
  expect(next.getByText('10:00 AM')).toBeTruthy();
  expect(next.getByText('Grace Hopper, Resume review')).toBeTruthy();
  expect(next.getByText('Science Hall 101, until 10:30 AM')).toBeTruthy();
  expect(next.getByText('You can cancel until 8:00 AM')).toBeTruthy();
});

test.each([
  ['2099-03-02T01:00:00-08:00', 'Your next session is today'],
  ['2099-03-01T23:30:00-08:00', 'Your next session is tomorrow'],
  ['2099-02-26T09:00:00-08:00', 'Your next session is on Monday, Mar 2'],
  ['2099-03-02T10:10:00-08:00', 'Your session is on now']
])('at %s Home says "%s"', async (now, heading) => {
  at(now);
  server.on('GET /bookings/student', ok([booking]));
  openAppAsStudent();
  expect(await screen.findByRole('heading', { name: heading })).toBeTruthy();
});

test('once a session ends while Home is open, it stops being the next one', async () => {
  at('2099-03-02T10:29:30-08:00');
  server.on('GET /bookings/student', ok([booking]));
  openAppAsStudent();
  await screen.findByRole('heading', { name: 'Your session is on now' });
  await vi.advanceTimersByTimeAsync(61_000);
  expect(await screen.findByRole('heading', { name: 'Nothing booked yet' })).toBeTruthy();
});

test('an online session offers the meeting link', async () => {
  server.on('GET /bookings/student', ok([{ ...booking, mode: 'ONLINE', building: null, room: null,
    meetingLink: 'https://meet.example/grace' }]));
  openAppAsStudent();
  const next = within(await screen.findByRole('region', { name: 'Next session' }));
  expect(next.getByText('Online, until 10:30 AM')).toBeTruthy();
  expect(next.getByRole('link', { name: 'Join meeting' }).getAttribute('href')).toBe('https://meet.example/grace');
});

test('with nothing booked, Home says so and leads to finding a tutor', async () => {
  const user = openAppAsStudent();
  expect(await screen.findByRole('heading', { name: 'Nothing booked yet' })).toBeTruthy();
  await user.click(within(await home()).getByRole('link', { name: 'Find a tutor' }));
  expect(await screen.findByText('Grace Hopper')).toBeTruthy();
});

test('bookings that fail to load never look like nothing is booked', async () => {
  server.on('GET /bookings/student', fails());
  openAppAsStudent();
  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load your bookings");
  expect(screen.queryByText('Nothing booked yet')).toBeNull();
});

test('a new student is asked to fill in their profile first', async () => {
  server.on('GET /students/profile', fails(404));
  const user = openAppAsStudent();
  await user.click(await screen.findByRole('link', { name: 'Fill in your profile' }));
  expect(window.location.pathname).toBe('/profile');
});

test('hours waiting for an answer show on Home until they are answered, and stay in My bookings', async () => {
  server.on('GET /attendance/mine', ok([waiting, { ...waiting, attendanceId: 71, mentorName: 'Leo Self', status: 'CONFIRMED' }]));
  server.on('POST /attendance/70/confirm', () => {
    server.on('GET /attendance/mine', ok([{ ...waiting, status: 'CONFIRMED' }]));
    return ok({ ...waiting, status: 'CONFIRMED' });
  });
  const user = openAppAsStudent();
  const main = await home();
  expect(await within(main).findByText('Grace Hopper logged 25 minutes with you.')).toBeTruthy();
  expect(within(main).queryByText(/Leo Self/)).toBeNull();

  await user.click(within(main).getByRole('button', { name: 'Confirm' }));
  await screen.findByText('Thanks, your hours are confirmed.');
  await waitFor(() => expect(within(main).queryByRole('button', { name: 'Confirm' })).toBeNull());
  await openTab(user, 'My bookings');
  expect(await screen.findByText('You confirmed.')).toBeTruthy();
});

test('a subject on Home opens Find a tutor with that subject chosen', async () => {
  server.on('GET /subjects/tutored', ok([{ subjectId: 40, name: 'Math', courseNumbers: ['151'] }]));
  const user = openAppAsStudent();
  await user.click(await screen.findByRole('button', { name: 'Math' }));

  expect(window.location.pathname).toBe('/find');
  expect((await screen.findByRole('button', { name: 'Math' })).getAttribute('aria-pressed')).toBe('true');
  await waitFor(() => expect(server.requests('GET /mentors/directory').at(-1)?.params).toEqual({ subjectId: 40, size: 20 }));
});

test('subjects that fail to load say so, instead of looking like nobody tutors', async () => {
  server.on('GET /subjects/tutored', fails());
  openAppAsStudent();
  expect(await screen.findByText("We couldn't load subjects.")).toBeTruthy();
});

test('a subject chosen on Home starts fresh, without an earlier course or search', async () => {
  server.on('GET /subjects/tutored', ok([{ subjectId: 40, name: 'Math', courseNumbers: ['141', '151'] }]));
  const user = openAppAsStudent('/find');
  await user.click(await screen.findByRole('button', { name: 'Math' }));
  await user.selectOptions(await screen.findByLabelText('Course'), 'Math 151');
  await user.type(screen.getByRole('searchbox'), 'jane');
  await user.click(screen.getByRole('button', { name: 'Search' }));
  await waitFor(() => expect(server.requests('GET /mentors/directory').at(-1)?.params).toMatchObject({ keyword: 'jane' }));

  await openTab(user, 'Home');
  await user.click(await screen.findByRole('button', { name: 'Math' }));
  await waitFor(() => expect(server.requests('GET /mentors/directory').at(-1)?.params).toEqual({ subjectId: 40, size: 20 }));
  expect(screen.getByRole<HTMLInputElement>('searchbox').value).toBe('');
});
