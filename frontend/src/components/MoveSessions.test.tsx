import { screen, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { openAppAsMentor, openAppAsStudent, openTab } from '../test/app.tsx';
import { approvedMentor, booking, mentor, slot } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const PREVIEW = 'GET /availability/slots/7/move';
const MOVE = 'POST /availability/slots/7/move';

beforeEach(() => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /availability/slots', ok([slot]));
});

const openMove = async () => {
  const user = openAppAsMentor();
  await openTab(user, 'Availability');
  await user.click(await screen.findByRole('button', { name: 'Move' }));
  return user;
};

const save = () => screen.getByRole<HTMLButtonElement>('button', { name: 'Move sessions' });

test('moving this day and every later day sends the weekday and time, shows what moves, and refreshes', async () => {
  server.on(PREVIEW, ok({ movedSessionIds: [7, 8, 9], keptSessionIds: [], bookingIds: [20] }));
  server.on(MOVE, ok({ movedSessions: 3, keptSessions: 0, movedBookings: 1 }));
  const user = await openMove();

  expect(within(screen.getByLabelText('Move')).getAllByRole('option').map((option) => option.textContent)).toEqual([
    'This session only',
    'This day only',
    'This day and every later day'
  ]);
  await user.selectOptions(screen.getByLabelText('Move'), 'This day and every later day');
  await user.selectOptions(screen.getByLabelText('New day'), 'Thursday');
  await user.type(screen.getByLabelText('New start'), '15:00');

  expect(await screen.findByText('3 sessions will move.')).toBeTruthy();
  expect(screen.getByText('1 booking moves with them.')).toBeTruthy();
  expect(server.requests(PREVIEW).at(-1)?.params).toEqual({ scope: 'LATER', dayOfWeek: 'THURSDAY', startTime: '15:00' });
  const slotLoads = server.requests('GET /availability/slots').length;
  await user.click(save());

  expect(await screen.findByText('3 sessions moved.')).toBeTruthy();
  expect(server.requests(MOVE).map(({ body }) => body)).toEqual([
    { scope: 'LATER', date: null, dayOfWeek: 'THURSDAY', startTime: '15:00', seenBookingIds: [20] }
  ]);
  expect(server.requests('GET /availability/slots').length).toBeGreaterThan(slotLoads);
});

test('one session moves to a chosen date, and nothing loads until the date and time are chosen', async () => {
  server.on(PREVIEW, ok({ movedSessionIds: [7], keptSessionIds: [], bookingIds: [] }));
  server.on(MOVE, ok({ movedSessions: 1, keptSessions: 0, movedBookings: 0 }));
  const user = await openMove();

  expect(save().disabled).toBe(true);
  expect(server.requests(PREVIEW)).toEqual([]);
  await user.type(screen.getByLabelText('New date'), '2099-03-05');
  expect(server.requests(PREVIEW)).toEqual([]);
  await user.type(screen.getByLabelText('New start'), '10:00');
  expect(await screen.findByText('1 session will move.')).toBeTruthy();
  await user.click(save());

  expect(await screen.findByText('1 session moved.')).toBeTruthy();
  expect(server.requests(MOVE).map(({ body }) => body)).toEqual([
    { scope: 'SESSION', date: '2099-03-05', dayOfWeek: null, startTime: '10:00', seenBookingIds: [] }
  ]);
});

test('sessions within the hour show as staying, and a refused move says why and keeps the choice', async () => {
  server.on(PREVIEW, ok({ movedSessionIds: [8], keptSessionIds: [7], bookingIds: [] }));
  server.on(MOVE, () => {
    server.on(PREVIEW, fails(409, 'These times overlap slots you already published'));
    return fails(409, 'These times overlap slots you already published');
  });
  const user = await openMove();
  await user.selectOptions(screen.getByLabelText('Move'), 'This day only');
  await user.type(screen.getByLabelText('New date'), '2099-03-05');
  await user.type(screen.getByLabelText('New start'), '10:00');

  expect(await screen.findByText('1 session starting within the hour stays.')).toBeTruthy();
  expect(screen.getByText(/^Stays where it is: Monday, Mar 2, 2099, 10:00\sAM to 10:30\sAM$/)).toBeTruthy();
  await user.click(save());

  expect((await screen.findAllByText('These times overlap slots you already published')).length).toBeGreaterThan(0);
  expect(screen.getByLabelText<HTMLInputElement>('New start').value).toBe('10:00');
});

test('a student sees that their session moved, and which other booking it now overlaps', async () => {
  const moved = { ...booking, movedAt: '2099-02-20T09:00:00-08:00', cancelUntil: booking.startsAt,
    overlapsBookingIds: [12] };
  const other = { ...booking, bookingId: 12, mentor: { ...mentor, mentorId: 5, firstName: 'Leo' }, overlapsBookingIds: [] };
  server.on('GET /bookings/student', ok([moved, other]));
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');

  expect(await screen.findByText('Moved by your mentor on Friday, Feb 20, 2099. You can cancel any time before it starts.'))
    .toBeTruthy();
  expect(screen.getAllByText(/^Moved by your mentor/)).toHaveLength(1);
  expect(screen.getByText('This now overlaps your booking with Leo on Monday, Mar 2, 2099 at 10:00 AM.')).toBeTruthy();
  expect(screen.queryByText(/overlaps your booking with Grace/)).toBeNull();
});
