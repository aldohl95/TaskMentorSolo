import { screen, within } from '@testing-library/react';
import { beforeEach, expect, test, vi } from 'vitest';
import { openAppAsMentor } from '../test/app.tsx';
import { approvedMentor, booking, cancelledBooking, slot, student } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const at = (now: string) => vi.useFakeTimers({ shouldAdvanceTime: true, now: new Date(now) });

const today = (id: number, from: string, to: string, more = {}) => ({
  ...slot, slotId: id, capacity: 1, bookedCount: 0,
  startsAt: `2099-03-02T${from}:00-08:00`, endsAt: `2099-03-02T${to}:00-08:00`, ...more
});
const math151 = { courseId: 50, subjectId: 40, subject: 'Math', number: '151' };
const dropIn = { dropIn: true, capacity: 50, checkInCode: 'K7MQ2XPA', coursesOnly: true, courses: [math151] };

beforeEach(() => {
  at('2099-03-02T08:00:00-08:00');
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /bookings/mentor', ok([]));
  server.on('GET /availability/slots', ok([]));
});

const next = async () => within(await screen.findByRole('region', { name: 'Next session' }));

test('Today leads with the next session: who, what about, what they wrote, and where', async () => {
  server.on('GET /availability/slots', ok([
    today(5, '09:00', '09:30'),
    today(7, '10:00', '10:30', { bookedCount: 1 }),
    today(8, '16:00', '17:00', dropIn),
    today(9, '18:00', '18:30', { status: 'CANCELLED' })
  ]));
  server.on('GET /bookings/mentor', ok([
    { ...cancelledBooking('STUDENT'), bookingId: 8, slotId: 7, student: { ...student, firstName: 'Gone' } },
    { ...booking, studentMsg: 'Is two pages too long?' }
  ]));
  openAppAsMentor();

  expect(await screen.findByRole('heading', { name: '2 sessions today' })).toBeTruthy();
  const hero = await next();
  expect(hero.getByText('10:00 AM')).toBeTruthy();
  expect(hero.getByText('Ada Lovelace, Resume review')).toBeTruthy();
  expect(hero.getByText('“Is two pages too long?”')).toBeTruthy();
  expect(hero.getByText('Science Hall 101, until 10:30 AM')).toBeTruthy();
  expect(hero.getByRole('link', { name: 'Email Ada' }).getAttribute('href')).toBe('mailto:ada@test.example');

  const rest = within(screen.getByRole('region', { name: 'Also today' }));
  expect(rest.getByText('9:00 AM to 9:30 AM, open')).toBeTruthy();
  expect(rest.getByText('4:00 PM to 5:00 PM, drop-in')).toBeTruthy();
  expect(rest.getByText('K7MQ 2XPA')).toBeTruthy();
  expect(rest.queryByText(/6:00 PM/)).toBeNull();
});

test('a group session lists everyone coming', async () => {
  server.on('GET /availability/slots', ok([today(7, '10:00', '10:30', { capacity: 4, bookedCount: 2 })]));
  server.on('GET /bookings/mentor', ok([booking, { ...booking, bookingId: 10, task: null,
    student: { ...student, firstName: 'Leo', lastName: 'Self' } },
  { ...booking, bookingId: 11, slotId: 99, student: { ...student, firstName: 'Someone', lastName: 'Else' } }]));
  openAppAsMentor();
  const hero = await next();
  expect(hero.getByText('2 of 4 booked')).toBeTruthy();
  expect(hero.getByText('Ada Lovelace, Resume review')).toBeTruthy();
  expect(hero.getByText('Leo Self')).toBeTruthy();
  expect(hero.queryByText(/Someone Else/)).toBeNull();
});

test('a drop-in that comes next shows its check-in code', async () => {
  server.on('GET /availability/slots', ok([today(8, '16:00', '17:00', dropIn)]));
  openAppAsMentor();
  const hero = await next();
  expect(hero.getByText('Drop-in, Math 151')).toBeTruthy();
  expect(hero.getByText('Check-in code: K7MQ 2XPA')).toBeTruthy();
});

test('a paused drop-in shows no code, because students cannot check in to it', async () => {
  const paused = { ...dropIn, courses: [] };
  server.on('GET /availability/slots', ok([today(8, '16:00', '17:00', paused), today(9, '18:00', '19:00', paused)]));
  openAppAsMentor();
  const hero = await next();
  expect(hero.getByText('No courses listed, so students can’t check in')).toBeTruthy();
  expect(screen.queryByText(/K7MQ/)).toBeNull();
});

test('once a session ends while the page is open, Today moves on to the next one', async () => {
  at('2099-03-02T10:29:45-08:00');
  server.on('GET /availability/slots', ok([
    today(7, '10:00', '10:30', { bookedCount: 1 }), today(8, '16:00', '17:00', dropIn)
  ]));
  server.on('GET /bookings/mentor', ok([booking]));
  openAppAsMentor();
  expect(await screen.findByRole('heading', { name: '2 sessions today' })).toBeTruthy();
  await vi.advanceTimersByTimeAsync(61_000);
  expect(await screen.findByRole('heading', { name: '1 session today' })).toBeTruthy();
  expect((await next()).getByText('Drop-in, Math 151')).toBeTruthy();
});

test('with nothing today, it says when the next session is', async () => {
  at('2099-02-28T08:00:00-08:00');
  server.on('GET /availability/slots', ok([today(7, '10:00', '10:30', { bookedCount: 1 })]));
  server.on('GET /bookings/mentor', ok([booking]));
  openAppAsMentor();
  expect(await screen.findByRole('heading', { name: 'Your next session is on Monday, Mar 2' })).toBeTruthy();
  expect(screen.queryByRole('region', { name: 'Also today' })).toBeNull();
});

test('with nobody coming, it offers to add open times', async () => {
  const user = openAppAsMentor();
  expect(await screen.findByRole('heading', { name: 'No sessions coming up' })).toBeTruthy();
  await user.click(screen.getByRole('button', { name: 'Add open times' }));
  expect(window.location.pathname).toBe('/mentor/schedule');
});

test('sessions that fail to load never look like a free day', async () => {
  server.on('GET /availability/slots', fails());
  openAppAsMentor();
  expect(await screen.findByText("We couldn't load your sessions.")).toBeTruthy();
  expect(screen.queryByText('No sessions coming up')).toBeNull();
});

test('sessions still to log lead to Hours', async () => {
  const ended = { slotId: 3, startsAt: '2099-02-27T10:00:00-08:00', endsAt: '2099-02-27T10:30:00-08:00', dropIn: false,
    lengthMinutes: 30, logClosesAt: '2099-03-06T10:30:00-08:00', open: true, students: [], checkIns: [], log: null };
  server.on('GET /availability/hours', ok([ended, { ...ended, slotId: 4, open: false }]));
  const user = openAppAsMentor();
  expect(await screen.findByText('1 session to log')).toBeTruthy();
  await user.click(screen.getByRole('link', { name: 'Log hours' }));
  expect(window.location.pathname).toBe('/mentor/hours');
});

test.each([
  ['WAITING', null, /Waiting for approval/],
  ['REFUSED', 'Which company?', 'Which company?'],
  ['REMOVED', 'Repeated no-shows', 'Repeated no-shows']
])('a mentor who is %s is told on Today', async (approvalStatus, refusalReason, text) => {
  server.on('GET /mentors/profile', ok({ ...approvedMentor, approvalStatus, refusalReason }));
  openAppAsMentor();
  expect(await screen.findByText(text)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Add open times' })).toBeNull();
});

test('a new mentor with no profile is sent to fill it in', async () => {
  server.on('GET /mentors/profile', fails(404));
  const user = openAppAsMentor();
  await user.click(await screen.findByRole('link', { name: 'Open your profile' }));
  expect(window.location.pathname).toBe('/mentor/profile');
});

test('later online sessions have their meeting link too', async () => {
  const online = { mode: 'ONLINE', building: null, room: null, bookedCount: 1 };
  server.on('GET /availability/slots', ok([
    today(7, '10:00', '10:30', { ...online, meetingLink: 'https://meet.example/first' }),
    today(8, '14:00', '14:30', { ...online, meetingLink: 'https://meet.example/second' })
  ]));
  openAppAsMentor();
  const rest = within(await screen.findByRole('region', { name: 'Also today' }));
  expect(rest.getByRole('link', { name: 'Join meeting' }).getAttribute('href')).toBe('https://meet.example/second');
});

test('a drop-in keeps its code for the 15 minutes check-in stays open after it ends', async () => {
  at('2099-03-02T17:14:00-08:00');
  server.on('GET /availability/slots', ok([today(8, '16:00', '17:00', dropIn)]));
  openAppAsMentor();
  expect(await screen.findByRole('heading', { name: 'No sessions coming up' })).toBeTruthy();
  const rest = within(screen.getByRole('region', { name: 'Also today' }));
  expect(rest.getByText('K7MQ 2XPA')).toBeTruthy();
  expect(rest.getByText('4:00 PM to 5:00 PM, drop-in, check-in still open')).toBeTruthy();
  await vi.advanceTimersByTimeAsync(91_000);
  expect(screen.queryByText('K7MQ 2XPA')).toBeNull();
});

test('sessions to log that fail to load say so, instead of looking like none', async () => {
  server.on('GET /availability/hours', fails());
  openAppAsMentor();
  expect(await screen.findByText("We couldn't load your sessions to log.")).toBeTruthy();
});
