import { screen, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { openApp, openAppAsMentor, openAppAsStudent, openTab } from '../test/app.tsx';
import { approvedMentor, loginAs, ownStudent } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const times = { startsAt: '2026-12-20T10:00:00-08:00', endsAt: '2026-12-20T10:30:00-08:00' };
const booked = { slotId: 8, ...times, dropIn: false, lengthMinutes: 30, logClosesAt: '2027-01-03T10:30:00-08:00', open: true,
  checkIns: [],
  students: [{ bookingId: 11, studentName: 'Ana Lopez' }, { bookingId: 12, studentName: 'Leo Park' }], log: null };
const dropIn = { ...booked, slotId: 9, dropIn: true, students: [],
  checkIns: [{ attendanceId: 71, bookingId: null, studentName: 'Kai Wong', source: 'CHECK_IN', status: 'CONFIRMED', reason: null }] };
const log = { hourLogId: 5, slotId: 8, minutes: 25, walkIns: 0, status: 'LOGGED', reason: null,
  attendees: [{ attendanceId: 70, bookingId: 11, studentName: 'Ana Lopez', source: 'BOOKING', status: 'WAITING', reason: null }],
  changes: [{ kind: 'LOGGED', studentName: null, oldValue: null, newValue: 25, changedAt: '2026-12-20T11:00:00-08:00' }] };

const openHours = async (sessions: unknown[]) => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /availability/hours', ok(sessions));
  const user = openAppAsMentor();
  await openTab(user, 'Hours');
  return user;
};

test('a tutor logs an ended session with the minutes and who came', async () => {
  server.on('POST /availability/slots/8/hours', ok(log));
  const user = await openHours([booked]);
  await user.click(await screen.findByRole('checkbox', { name: 'Ana Lopez came' }));
  const minutes = screen.getByRole('spinbutton', { name: 'Minutes *' });
  expect((minutes as HTMLInputElement).value).toBe('30');
  await user.clear(minutes);
  await user.type(minutes, '25');
  await user.click(screen.getByRole('button', { name: 'Save log' }));

  expect(await screen.findByText('Hours logged.')).toBeTruthy();
  expect(server.requests('POST /availability/slots/8/hours')[0]?.body).toEqual({ minutes: 25, presentBookingIds: [11], walkIns: 0 });
});

test('a drop-in asks for walk-ins instead of who came', async () => {
  server.on('POST /availability/slots/9/hours', ok({ ...log, slotId: 9, attendees: [], walkIns: 3 }));
  const user = await openHours([dropIn]);
  await user.type(await screen.findByRole('spinbutton', { name: "Walk-ins who didn't check in" }), '3');
  expect(screen.getByText('Checked in: Kai Wong')).toBeTruthy();
  expect(screen.queryByRole('checkbox')).toBeNull();
  await user.click(screen.getByRole('button', { name: 'Save log' }));

  await screen.findByText('Hours logged.');
  expect(server.requests('POST /availability/slots/9/hours')[0]?.body).toEqual({ minutes: 30, presentBookingIds: [], walkIns: 3 });
});

test('a logged session shows who came and its history, and the tutor can change it', async () => {
  server.on('PUT /availability/slots/8/hours', ok({ ...log, minutes: 20 }));
  const user = await openHours([{ ...booked, log }]);

  expect(await screen.findByText('Ana Lopez: waiting for them to confirm')).toBeTruthy();
  expect(screen.getByText('Logged 25 minutes')).toBeTruthy();
  await user.click(screen.getByRole('button', { name: 'Change log' }));
  expect((screen.getByRole('checkbox', { name: 'Ana Lopez came' }) as HTMLInputElement).checked).toBe(true);
  const minutes = screen.getByRole('spinbutton', { name: 'Minutes *' });
  await user.clear(minutes);
  await user.type(minutes, '20');
  await user.click(screen.getByRole('button', { name: 'Save log' }));

  expect(await screen.findByText('Log changed.')).toBeTruthy();
  expect(server.requests('PUT /availability/slots/8/hours')[0]?.body).toEqual({ minutes: 20, presentBookingIds: [11], walkIns: 0 });
});

test('a refused change says why, and a settled log shows its reason and cannot change', async () => {
  server.on('PUT /availability/slots/8/hours', fails(409, 'A student has confirmed this log, so the minutes are fixed'));
  const rejected = { ...booked, slotId: 10, log: { ...log, slotId: 10, attendees: [], status: 'REJECTED', reason: 'Nobody was there' } };
  const user = await openHours([{ ...booked, log }, rejected]);
  await user.click(await screen.findByRole('button', { name: 'Change log' }));
  await user.click(screen.getByRole('button', { name: 'Save log' }));

  expect(await screen.findByText('A student has confirmed this log, so the minutes are fixed')).toBeTruthy();
  const settled = screen.getByText('Rejected: Nobody was there').closest('li') as HTMLElement;
  expect(within(settled).queryByRole('button', { name: 'Change log' })).toBeNull();
});

const waiting = { attendanceId: 70, slotId: 8, ...times, mentorName: 'Grace Hopper', minutes: 25, source: 'BOOKING',
  status: 'WAITING', waitingForAdmin: false, reason: null };

const openBookings = async (rows: unknown[]) => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /mentors/search', ok([]));
  server.on('GET /attendance/mine', ok(rows));
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');
  return user;
};

test('a student confirms their hours', async () => {
  server.on('POST /attendance/70/confirm', ok({ ...waiting, status: 'CONFIRMED' }));
  const user = await openBookings([waiting]);

  expect(await screen.findByText('Grace Hopper logged 25 minutes with you.')).toBeTruthy();
  await user.click(screen.getByRole('button', { name: 'Confirm' }));

  expect(await screen.findByText('Thanks, your hours are confirmed.')).toBeTruthy();
  expect(server.requests('POST /attendance/70/confirm')).toHaveLength(1);
});

test('a student says they were not there, and sees why rows were rejected, with no mention of admins', async () => {
  server.on('POST /attendance/70/dispute', ok({ ...waiting, status: 'DISPUTED', waitingForAdmin: true }));
  const rejected = { ...waiting, attendanceId: 71, slotId: 9, status: 'REJECTED', reason: 'Not on the sign-in sheet' };
  const disputed = { ...waiting, attendanceId: 72, slotId: 10, status: 'DISPUTED', waitingForAdmin: true };
  const user = await openBookings([waiting, rejected, disputed]);
  await user.click(await screen.findByRole('button', { name: "I wasn't there" }));

  expect(await screen.findByText("Thanks. We'll review these hours.")).toBeTruthy();
  expect(server.requests('POST /attendance/70/dispute')).toHaveLength(1);
  expect(screen.getByText('Rejected: Not on the sign-in sheet')).toBeTruthy();
  expect(screen.getByText("You said you weren't there. Waiting for review.")).toBeTruthy();
  expect(screen.queryByText(/admin/i)).toBeNull();
});

const disputedRow = { attendanceId: 70, slotId: 8, ...times, mentorName: 'Grace Hopper', studentName: 'Ana Lopez',
  collegeId: '012345678', minutes: 25, status: 'DISPUTED', reason: null };
const emptySession = { hourLogId: 5, slotId: 9, ...times, mentorName: 'Grace Hopper', dropIn: true, minutes: 30, walkIns: 4,
  status: 'LOGGED', reason: null };

const openAdmin = async (tab: string) => {
  server.on('GET /admin/mentors', ok([]));
  server.on('GET /admin/attendance', ok({ rows: [disputedRow], sessions: [emptySession] }));
  const user = openApp(loginAs('ADMIN'));
  await openTab(user, tab);
  return user;
};

test('an admin rejects a disputed row with a reason, and confirms a session nobody came to', async () => {
  server.on('POST /admin/attendance/70/reject', ok({ ...disputedRow, status: 'REJECTED', reason: 'Not on the sheet' }));
  server.on('POST /admin/hours/5/confirm', ok({ ...emptySession, status: 'ADMIN_CONFIRMED' }));
  const user = await openAdmin('Hours');
  const row = (await screen.findByText('Ana Lopez (012345678)')).closest('li') as HTMLElement;
  expect(within(row).getByText('Ana Lopez said they weren’t there')).toBeTruthy();
  await user.click(within(row).getByRole('button', { name: 'Reject' }));
  await user.type(within(row).getByRole('textbox', { name: 'Reason (the tutor and student will read this) *' }), 'Not on the sheet');
  await user.click(within(row).getByRole('button', { name: 'Send rejection' }));

  expect(await screen.findByText('Rejected. The tutor and student will see your reason.')).toBeTruthy();
  expect(server.requests('POST /admin/attendance/70/reject')[0]?.body).toEqual({ reason: 'Not on the sheet' });

  const session = screen.getByText('Drop-in nobody checked into, 4 walk-ins').closest('li') as HTMLElement;
  await user.click(within(session).getByRole('button', { name: 'Confirm' }));
  expect(await screen.findByText('Confirmed.')).toBeTruthy();
  expect(server.requests('POST /admin/hours/5/confirm')).toHaveLength(1);
});

const ana = { studentId: 3, firstName: 'Ana', lastName: 'Lopez', email: 'ana@test.example', collegeId: '012345678',
  changes: [] };

test('an admin finds a student by their whole email and changes their college ID with a reason', async () => {
  server.on('POST /admin/students/search', ({ body }) =>
    (body as { email: string }).email === 'ana@test.example' ? ok(ana) : fails(404, 'No student has that email'));
  server.on('PUT /admin/students/3/college-id', ok({ ...ana, collegeId: '123456789',
    changes: [{ oldId: '012345678', newId: '123456789', reason: 'Typo', changedAt: '2026-12-21T09:00:00-08:00' }] }));
  const user = await openAdmin('Students');
  const email = screen.getByRole('textbox', { name: 'Student email' });
  await user.type(email, 'ana@test');
  await user.click(screen.getByRole('button', { name: 'Find' }));
  expect(await screen.findByText('No student has that email')).toBeTruthy();

  await user.clear(email);
  await user.type(email, 'ana@test.example');
  await user.click(screen.getByRole('button', { name: 'Find' }));
  expect(await screen.findByText('College ID: 012345678')).toBeTruthy();
  await user.type(screen.getByRole('textbox', { name: 'New college ID *' }), '123456789');
  await user.type(screen.getByRole('textbox', { name: 'Reason *' }), 'Typo');
  await user.click(screen.getByRole('button', { name: 'Change college ID' }));

  expect(await screen.findByText("Ana Lopez's college ID is now 123456789.")).toBeTruthy();
  expect(server.requests('PUT /admin/students/3/college-id')[0]?.body).toEqual({ collegeId: '123456789', reason: 'Typo' });
  expect(screen.getByText('012345678 → 123456789: Typo')).toBeTruthy();
});

test('a student with no name on their profile is still shown by email', async () => {
  server.on('POST /admin/students/search', ok({ ...ana, firstName: null, lastName: null }));
  server.on('PUT /admin/students/3/college-id', ok({ ...ana, firstName: null, lastName: null, collegeId: '123456789' }));
  const user = await openAdmin('Students');
  await user.type(screen.getByRole('textbox', { name: 'Student email' }), 'ana@test.example');
  await user.click(screen.getByRole('button', { name: 'Find' }));
  await user.type(await screen.findByRole('textbox', { name: 'New college ID *' }), '123456789');
  await user.type(screen.getByRole('textbox', { name: 'Reason *' }), 'Typo');
  await user.click(screen.getByRole('button', { name: 'Change college ID' }));

  expect(await screen.findByText("ana@test.example's college ID is now 123456789.")).toBeTruthy();
  expect(screen.queryByText(/null/)).toBeNull();
});

beforeEach(() => {
  server.on('GET /bookings/mentor', ok([]));
  server.on('GET /availability/slots', ok([]));
});

test('a session whose logging has closed shows its log and reason, with nothing to change', async () => {
  const rejectedRow = { ...log.attendees[0], status: 'REJECTED', reason: 'Not on the sheet' };
  await openHours([{ ...booked, open: false, log: { ...log, attendees: [rejectedRow] } }]);

  expect(await screen.findByText('Ana Lopez: rejected: Not on the sheet')).toBeTruthy();
  expect(screen.getByText(/Logging closed on/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Change log' })).toBeNull();
});

test('a student is told when their hours could not load', async () => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /mentors/search', ok([]));
  server.on('GET /attendance/mine', fails(500));
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');

  expect(await screen.findByText("We couldn't load your tutoring hours.")).toBeTruthy();
});
