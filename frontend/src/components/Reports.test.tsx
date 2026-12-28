import { fireEvent, screen, within } from '@testing-library/react';
import { beforeEach, expect, test, vi } from 'vitest';
import { openApp, openAppAsMentor, openTab } from '../test/app.tsx';
import { approvedMentor, loginAs, waitingMentor } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const row = { slotId: 8, kind: 'STUDENT', startsAt: '2026-12-20T10:00:00-08:00',
  endsAt: '2026-12-20T10:30:00-08:00', tutorName: 'Grace Hopper', course: 'Math 151', studentName: 'Ana Lopez',
  minutes: 25, walkIns: null, status: 'CONFIRMED', counted: true };
const report = {
  from: '2026-12-01',
  to: '2026-12-21',
  rows: [
    row,
    { ...row, slotId: 9, studentName: 'Leo Park', status: 'WAITING', counted: false },
    { ...row, slotId: 10, kind: 'WALK_INS', studentName: null, walkIns: 4, status: 'UNVERIFIED', counted: false },
    { ...row, slotId: 11, kind: 'NOBODY_CAME', studentName: null, status: 'WAITING', counted: false },
    { ...row, slotId: 12, kind: 'NO_CHECK_INS', studentName: null, status: 'ADMIN_CONFIRMED', counted: true }
  ],
  studentMinutes: 25,
  tutorMinutes: 50
};

const saved: { name: string; text: Promise<string> }[] = [];

beforeEach(() => {
  saved.length = 0;
  vi.spyOn(URL, 'createObjectURL').mockImplementation(() => 'blob:report');
  vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => {});
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (this: HTMLAnchorElement) {
    const blob = vi.mocked(URL.createObjectURL).mock.calls.at(-1)?.[0] as Blob;
    saved.push({ name: this.download, text: blob.text() });
  });
  server.on('GET /bookings/mentor', ok([]));
  server.on('GET /availability/slots', ok([]));
});

const openTutorReport = async () => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  const user = openAppAsMentor();
  await openTab(user, 'Hours');
  return user;
};

const setDate = (label: string, value: string) => fireEvent.change(screen.getByLabelText(label), { target: { value } });

test('a tutor first sees the dates the server chose, one row per student, walk-ins, empty sessions and both totals', async () => {
  server.on('GET /reports/hours', ok(report));
  await openTutorReport();

  expect(await screen.findByText('Student-minutes: 25')).toBeTruthy();
  expect(screen.getByText('Tutor-minutes: 50')).toBeTruthy();
  const table = screen.getByRole('table');
  expect(within(table).getAllByRole('columnheader').map((heading) => heading.textContent))
    .toEqual(['Date', 'Time', 'Course', 'Student', 'Minutes', 'Status', 'Counted']);
  expect(within(table).getAllByRole('row')[1]?.textContent)
    .toBe('Sunday, Dec 20, 202610:00 AM to 10:30 AMMath 151Ana Lopez25ConfirmedYes');
  expect(within(table).getByText('Unverified walk-ins: 4')).toBeTruthy();
  expect(within(table).getByText('Nobody came')).toBeTruthy();
  expect(within(table).getByText('No check-ins')).toBeTruthy();
  expect(within(table).queryByText('Grace Hopper')).toBeNull();
  expect(server.requests('GET /reports/hours')[0]?.params).toEqual({});
  expect((screen.getByLabelText('From') as HTMLInputElement).value).toBe('2026-12-01');
  expect((screen.getByLabelText('To') as HTMLInputElement).value).toBe('2026-12-21');
});

test('a tutor picks other dates and downloads the same rows as a CSV', async () => {
  server.on('GET /reports/hours', ok(report));
  server.on('GET /reports/hours.csv', ok('"Date","Start"\r\n'));
  const user = await openTutorReport();
  await screen.findByText('Student-minutes: 25');
  setDate('From', '2026-11-01');
  setDate('To', '2026-11-30');
  await vi.waitFor(() =>
    expect(server.requests('GET /reports/hours').at(-1)?.params).toEqual({ from: '2026-11-01', to: '2026-11-30' }));

  await user.click(screen.getByRole('button', { name: 'Download CSV' }));

  await vi.waitFor(() => expect(saved).toHaveLength(1));
  expect(saved[0]?.name).toBe('hours-2026-11-01-to-2026-11-30.csv');
  expect(await saved[0]?.text).toBe('"Date","Start"\r\n');
  expect(server.requests('GET /reports/hours.csv')[0]?.params).toEqual({ from: '2026-11-01', to: '2026-11-30' });
});

test('a refused range says why', async () => {
  server.on('GET /reports/hours', fails(400, 'The start date must not be after the end date'));
  await openTutorReport();

  expect(await screen.findByText(/We couldn't load your report/)).toBeTruthy();
});

test('an admin filters the report by tutor, removed ones included, sees the tutor column, and downloads that tutor’s CSV', async () => {
  const grace = { ...waitingMentor, approvalStatus: 'APPROVED' };
  const alan = { ...waitingMentor, mentorId: 3, firstName: 'Alan', lastName: 'Turing', approvalStatus: 'REMOVED',
    refusalReason: 'Left the college' };
  server.on('GET /admin/mentors', ({ params }) =>
    ok((params as { status: string }).status === 'REMOVED' ? [alan] : [grace]));
  server.on('GET /admin/reports/hours', ok(report));
  server.on('GET /admin/reports/hours.csv', ok('csv'));
  const user = openApp(loginAs('ADMIN'));
  await openTab(user, 'Reports');
  const tutor = await screen.findByRole('combobox', { name: 'Tutor' });
  await screen.findByRole('option', { name: 'Alan Turing (removed)' });
  await user.selectOptions(tutor, 'Grace Hopper');

  await vi.waitFor(() => expect(server.requests('GET /admin/reports/hours').at(-1)?.params)
    .toEqual({ mentorId: grace.mentorId }));
  expect(within(screen.getByRole('table')).getAllByText('Grace Hopper').length).toBeGreaterThan(0);
  await user.click(screen.getByRole('button', { name: 'Download CSV' }));
  await vi.waitFor(() => expect(saved).toHaveLength(1));
  expect(server.requests('GET /admin/reports/hours.csv')[0]?.params)
    .toEqual({ from: '2026-12-01', to: '2026-12-21', mentorId: grace.mentorId });
});
