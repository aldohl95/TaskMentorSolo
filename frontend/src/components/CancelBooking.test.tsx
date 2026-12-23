import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { openAppAsStudent } from '../test/app.tsx';
import { booking, cancelledBooking, ownStudent } from '../test/data.ts';
import { fails, ok, server, type Reply } from '../test/fakeServer.ts';

beforeEach(() => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /bookings/student', ok([booking]));
});

const openCancel = async () => {
  const user = openAppAsStudent('/bookings');
  await user.click(await screen.findByRole('button', { name: 'Cancel booking' }));
  return { user, dialog: within(await screen.findByRole('dialog', { name: 'Cancel this booking?' })) };
};

test('cancelling asks first, names the session, and sends the reason', async () => {
  server.on('POST /bookings/9/cancel', () => {
    server.on('GET /bookings/student', ok([cancelledBooking('STUDENT')]));
    return ok(cancelledBooking('STUDENT'));
  });
  const { user, dialog } = await openCancel();
  expect(dialog.getByText('Grace Hopper, Monday, Mar 2, 2099, 10:00 AM to 10:30 AM')).toBeTruthy();
  await user.type(dialog.getByLabelText('Tell your mentor why (optional)'), '  I have an exam ');
  await user.click(dialog.getByRole('button', { name: 'Cancel booking' }));

  expect(await screen.findByText('Booking cancelled')).toBeTruthy();
  expect(screen.queryByRole('dialog')).toBeNull();
  expect(server.requests('POST /bookings/9/cancel')[0]?.body).toEqual({ reason: 'I have an exam' });
});

test('keeping the booking, or pressing Escape, cancels nothing', async () => {
  const { user, dialog } = await openCancel();
  await user.click(dialog.getByRole('button', { name: 'Keep booking' }));
  expect(screen.queryByRole('dialog')).toBeNull();

  await user.click(screen.getByRole('button', { name: 'Cancel booking' }));
  fireEvent(await screen.findByRole('dialog'), new Event('cancel', { cancelable: true }));
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull());
  expect(server.requests('POST /bookings/9/cancel')).toEqual([]);
});

test('a refused cancellation says why in the dialog and keeps the reason typed', async () => {
  server.on('POST /bookings/9/cancel', fails(409, 'It is too late to cancel this booking'));
  const { user, dialog } = await openCancel();
  await user.type(dialog.getByLabelText('Tell your mentor why (optional)'), 'I have an exam');
  await user.click(dialog.getByRole('button', { name: 'Cancel booking' }));

  expect((await dialog.findByRole('alert')).textContent).toBe('It is too late to cancel this booking');
  expect(dialog.getByDisplayValue('I have an exam')).toBeTruthy();
});

test('while a cancellation is being saved, the dialog cannot be left, so its answer is always seen', async () => {
  let answer: (reply: Reply) => void = () => {};
  server.on('POST /bookings/9/cancel', () => new Promise((resolve) => (answer = resolve)));
  const { user, dialog } = await openCancel();
  await user.click(dialog.getByRole('button', { name: 'Cancel booking' }));

  expect(dialog.getByRole<HTMLButtonElement>('button', { name: 'Keep booking' }).disabled).toBe(true);
  fireEvent(screen.getByRole('dialog'), new Event('cancel', { cancelable: true }));
  screen.getByRole<HTMLDialogElement>('dialog').close();
  fireEvent(screen.getByRole('dialog', { hidden: true }), new Event('close'));
  expect(screen.getByRole<HTMLDialogElement>('dialog').open).toBe(true);

  await act(async () => answer(fails(409, 'It is too late to cancel this booking')));
  expect(dialog.getByRole('alert').textContent).toBe('It is too late to cancel this booking');
  expect(dialog.getByRole<HTMLButtonElement>('button', { name: 'Keep booking' }).disabled).toBe(false);
});

test('a dialog the browser closes by itself is really closed', async () => {
  const { user } = await openCancel();
  screen.getByRole<HTMLDialogElement>('dialog').close();
  fireEvent(screen.getByRole('dialog', { hidden: true }), new Event('close'));
  await user.click(screen.getByRole('button', { name: 'Cancel booking' }));
  expect(await screen.findByRole('dialog', { name: 'Cancel this booking?' })).toBeTruthy();
});

test('bookings are split into those coming up and those past, each in its place', async () => {
  const past = { ...booking, bookingId: 10, startsAt: '2020-03-02T10:00:00-08:00', endsAt: '2020-03-02T10:30:00-08:00',
    mentor: { ...booking.mentor, firstName: 'Leo', lastName: 'Self' } };
  server.on('GET /bookings/student', ok([past, booking]));
  openAppAsStudent('/bookings');
  const group = async (name: string) =>
    within((await screen.findByRole('heading', { name })).closest('section') as HTMLElement);
  expect((await group('Coming up')).getByText('Grace Hopper')).toBeTruthy();
  expect((await group('Coming up')).queryByText('Leo Self')).toBeNull();
  expect((await group('Past')).getByText('Leo Self')).toBeTruthy();
});
