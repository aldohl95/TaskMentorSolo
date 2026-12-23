import { screen, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { openAppAsMentor, openAppAsStudent, openTab } from '../test/app.tsx';
import { approvedMentor, booking, cancelledBooking, openSlot, slot } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const PREVIEW = 'GET /availability/slots/7/shorten';
const SHORTEN = 'POST /availability/slots/7/shorten';
const END_PREVIEW = 'GET /availability/slots/7/end-hours';
const END = 'POST /availability/slots/7/end-hours';

beforeEach(() => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /availability/slots', ok([slot]));
});

const openShorten = async () => {
  const user = openAppAsMentor();
  await openTab(user, 'Availability');
  await user.click(await screen.findByRole('button', { name: 'Shorten hours' }));
  return user;
};

const options = (label: string) =>
  within(screen.getByLabelText(label)).getAllByRole('option').map((option) => option.textContent);

const save = (name: string) => screen.getByRole<HTMLButtonElement>('button', { name });

test('the times offered are the session edges of those hours, and nothing loads until they change', async () => {
  await openShorten();

  expect(options('New start')).toEqual(['10:00 AM', '10:30 AM', '11:00 AM', '11:30 AM']);
  expect(options('New end')).toEqual(['10:30 AM', '11:00 AM', '11:30 AM', '12:00 PM']);
  expect(options('Change')).toEqual(['This day only', 'This day and every later day']);
  expect(screen.getByText('Choose new times to see what changes.')).toBeTruthy();
  expect(save('Shorten hours').disabled).toBe(true);
  expect(server.requests(PREVIEW)).toEqual([]);
});

test('a mentor shortens later days, sees what goes, and gives a reason for the bookings it cancels', async () => {
  server.on(PREVIEW, ok({ cancelledSessionIds: [8, 9], keptSessionIds: [], bookingIds: [20] }));
  server.on(SHORTEN, ok({ cancelledSessions: 2, keptSessions: 0, cancelledBookings: 1 }));
  const user = await openShorten();
  await user.selectOptions(screen.getByLabelText('Change'), 'This day and every later day');
  await user.selectOptions(screen.getByLabelText('New end'), '11:00 AM');

  expect(await screen.findByText('2 sessions will be cancelled.')).toBeTruthy();
  expect(screen.getByText('1 booking will be cancelled.')).toBeTruthy();
  expect(server.requests(PREVIEW).at(-1)?.params).toEqual({ scope: 'LATER', startTime: '10:00', endTime: '11:00' });
  expect(save('Shorten hours').disabled).toBe(true);
  await user.type(screen.getByLabelText(/your students will read this/), 'Department meeting moved');
  const slotLoads = server.requests('GET /availability/slots').length;
  const previews = server.requests(PREVIEW).length;
  await user.click(save('Shorten hours'));

  expect(await screen.findByText('2 sessions cancelled. 1 booking was cancelled.')).toBeTruthy();
  expect(server.requests(PREVIEW)).toHaveLength(previews);
  expect(server.requests(SHORTEN).map(({ body }) => body)).toEqual([
    { scope: 'LATER', startTime: '10:00', endTime: '11:00', seenBookingIds: [20], cancelReason: 'Department meeting moved' }
  ]);
  expect(server.requests('GET /availability/slots').length).toBeGreaterThan(slotLoads);
});

test('sessions within the hour are shown as staying, and no reason is asked when no booking is cancelled', async () => {
  server.on(PREVIEW, ok({ cancelledSessionIds: [9], keptSessionIds: [8], bookingIds: [] }));
  server.on(SHORTEN, ok({ cancelledSessions: 1, keptSessions: 1, cancelledBookings: 0 }));
  const user = await openShorten();
  await user.selectOptions(screen.getByLabelText('New start'), '10:30 AM');

  expect(await screen.findByText('1 session starting within the hour stays.')).toBeTruthy();
  expect(screen.queryByLabelText(/your students will read this/)).toBeNull();
  await user.click(save('Shorten hours'));

  expect(await screen.findByText('1 session cancelled. 1 session starting within the hour stays.')).toBeTruthy();
  expect(server.requests(SHORTEN).map(({ body }) => body)).toEqual([
    { scope: 'DAY', startTime: '10:30', endTime: '12:00', seenBookingIds: [], cancelReason: null }
  ]);
});

test('a refused change says why and keeps the chosen times', async () => {
  server.on(PREVIEW, fails(409, 'Sessions can be cancelled up to 1 hour before they start. Email your students instead'));
  const user = await openShorten();
  await user.selectOptions(screen.getByLabelText('New end'), '11:30 AM');

  expect(
    (await screen.findByRole('alert')).textContent
  ).toBe('Sessions can be cancelled up to 1 hour before they start. Email your students instead');
  expect(save('Shorten hours').disabled).toBe(true);
  expect(screen.getByLabelText<HTMLSelectElement>('New end').value).toBe('11:30');
});

test('bookings that change after the preview stop the save, and the new preview is shown', async () => {
  server.on(PREVIEW, ok({ cancelledSessionIds: [9], keptSessionIds: [], bookingIds: [] }));
  server.on(SHORTEN, () => {
    server.on(PREVIEW, ok({ cancelledSessionIds: [9], keptSessionIds: [], bookingIds: [21] }));
    return fails(409, 'The bookings for these sessions just changed. Check them and save again');
  });
  const user = await openShorten();
  await user.selectOptions(screen.getByLabelText('New end'), '11:30 AM');
  await screen.findByText('1 session will be cancelled.');
  await user.click(save('Shorten hours'));

  expect(await screen.findByText(/The bookings for these sessions just changed/)).toBeTruthy();
  expect(await screen.findByText('1 booking will be cancelled.')).toBeTruthy();
  expect(screen.getByLabelText<HTMLSelectElement>('New end').value).toBe('11:30');
});

test('ending the hours from a session shows what goes and always needs a reason', async () => {
  server.on(END_PREVIEW, ok({ cancelledSessionIds: [7, 8, 9], keptSessionIds: [], bookingIds: [20] }));
  server.on(END, ok({ cancelledSessions: 3, keptSessions: 0, cancelledBookings: 1 }));
  const user = openAppAsMentor();
  await openTab(user, 'Availability');
  await user.click(await screen.findByRole('button', { name: 'End these hours from here' }));

  expect(await screen.findByText('3 sessions will be cancelled.')).toBeTruthy();
  expect(screen.getByText('1 booking will be cancelled.')).toBeTruthy();
  expect(save('End hours').disabled).toBe(true);
  await user.type(screen.getByLabelText(/your students will read this/), 'Leaving for the term');
  await user.click(save('End hours'));

  expect(await screen.findByText('3 sessions cancelled. 1 booking was cancelled.')).toBeTruthy();
  expect(server.requests(END_PREVIEW)).toHaveLength(1);
  expect(server.requests(END).map(({ body }) => body)).toEqual([
    { seenBookingIds: [20], cancelReason: 'Leaving for the term' }
  ]);
});

test('a booking the server says can be booked again offers another time with that mentor, and no other does', async () => {
  const again = { ...cancelledBooking('MENTOR'), cancelReason: 'Department meeting moved', canBookAgain: true };
  const removedSince = { ...cancelledBooking('MENTOR'), bookingId: 10, canBookAgain: false };
  const byAdmin = { ...cancelledBooking('ADMIN'), bookingId: 11, canBookAgain: false };
  server.on('GET /bookings/student', ok([again, removedSince, byAdmin, { ...booking, bookingId: 12 }]));
  server.on('GET /mentors/2/slots', ok([openSlot]));
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');

  expect(await screen.findAllByRole('button', { name: 'Book another time with Grace' })).toHaveLength(1);
  await user.click(screen.getByRole('button', { name: 'Book another time with Grace' }));

  expect(await screen.findByRole('radio')).toBeTruthy();
});

test('booking another time says the details were emailed', async () => {
  const cancelled = { ...cancelledBooking('MENTOR'), cancelReason: 'Department meeting moved', canBookAgain: true };
  server.on('GET /bookings/student', ok([cancelled]));
  server.on('GET /mentors/2/slots', ok([openSlot]));
  server.on('POST /bookings', ok(booking));
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');
  await user.click(await screen.findByRole('button', { name: 'Book another time with Grace' }));

  await user.click(await screen.findByRole('radio'));
  await user.click(screen.getByRole('button', { name: 'Book' }));

  expect(await screen.findByText("Session booked! We've emailed you the details.")).toBeTruthy();
});

test('the times offered step by the session length, even when a clock change stretches a session', async () => {
  server.on('GET /availability/slots', ok([{ ...slot, endsAt: '2099-03-02T11:30:00-08:00' }]));
  await openShorten();

  expect(options('New end')).toEqual(['10:30 AM', '11:00 AM', '11:30 AM', '12:00 PM']);
});
