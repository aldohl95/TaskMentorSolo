import { screen, waitFor, within } from '@testing-library/react';
import { beforeEach, expect, test, vi } from 'vitest';
import { makeTimeSkippable, openAppAsStudent, openTab, skipMinutes } from '../test/app.tsx';
import { booking, cancelledBooking, mentor, openSlot, ownStudent } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

beforeEach(() => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /mentors/search', ok([mentor]));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /mentors/2/slots', ok([openSlot]));
});

const tryAgain = { name: 'Try again' };

test('a profile that fails to load offers a retry and no form to overwrite it with', async () => {
  server.on('GET /students/profile', fails());
  const user = openAppAsStudent();

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load your profile");
  expect(screen.queryByRole('button', { name: 'Save Profile' })).toBeNull();

  server.on('GET /students/profile', ok(ownStudent));
  await user.click(screen.getByRole('button', tryAgain));
  expect(await screen.findByDisplayValue('Ada')).toBeTruthy();
});

test('a new student with no profile gets a blank form, not an error', async () => {
  server.on('GET /students/profile', fails(404));
  openAppAsStudent();

  expect(await screen.findByRole('button', { name: 'Save Profile' })).toBeTruthy();
  expect(screen.queryByRole('alert')).toBeNull();
});

test('unsaved profile edits survive a long visit to another tab', async () => {
  makeTimeSkippable();
  const user = openAppAsStudent();
  await user.type(await screen.findByDisplayValue('Maths'), ' and poetry');

  await openTab(user, 'My Bookings');
  await skipMinutes(30);
  await openTab(user, 'My Profile');

  expect(await screen.findByDisplayValue('Maths and poetry')).toBeTruthy();
});

test('saving the profile sends the edits and confirms', async () => {
  server.on('PUT /students/profile', ok({ ...ownStudent, bio: 'Maths and poetry' }));
  const user = openAppAsStudent();
  await user.type(await screen.findByDisplayValue('Maths'), ' and poetry');
  await user.click(screen.getByRole('button', { name: 'Save Profile' }));

  expect(await screen.findByText('Profile updated successfully!')).toBeTruthy();
  expect(server.requests('PUT /students/profile')[0]?.body).toMatchObject({ bio: 'Maths and poetry' });
});

test('mentors that fail to load offer a retry', async () => {
  server.on('GET /mentors/search', fails());
  const user = openAppAsStudent();
  await openTab(user, 'Find Mentors');

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load mentors");

  server.on('GET /mentors/search', ok([mentor]));
  await user.click(screen.getByRole('button', tryAgain));
  expect(await screen.findByText('Grace Hopper')).toBeTruthy();
});

test('a search that fails does not leave the old results looking like its answer', async () => {
  const user = openAppAsStudent();
  await openTab(user, 'Find Mentors');
  await screen.findByText('Grace Hopper');

  server.on('GET /mentors/search', fails());
  await user.type(screen.getByPlaceholderText(/Search by name/), 'cobol');
  await user.click(screen.getByRole('button', { name: 'Search' }));

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load mentors");
  expect(screen.queryByText('Grace Hopper')).toBeNull();
  expect(server.requests('GET /mentors/search').at(-1)?.params).toEqual({ keyword: 'cobol' });
});

test('a search with no matches says so', async () => {
  server.on('GET /mentors/search', ok([]));
  const user = openAppAsStudent();
  await openTab(user, 'Find Mentors');

  expect(await screen.findByText('No mentors found.')).toBeTruthy();
});

test('searching for the same words again asks the server again', async () => {
  const user = openAppAsStudent();
  await openTab(user, 'Find Mentors');
  await screen.findByText('Grace Hopper');
  const before = server.requests('GET /mentors/search').length;

  await user.click(screen.getByRole('button', { name: 'Search' }));

  await waitFor(() => expect(server.requests('GET /mentors/search').length).toBe(before + 1));
});

test('bookings that fail to load offer a retry and never look like an empty list', async () => {
  server.on('GET /bookings/student', fails());
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load your bookings");
  expect(screen.queryByText(/No bookings yet/)).toBeNull();

  server.on('GET /bookings/student', ok([booking]));
  await user.click(screen.getByRole('button', tryAgain));
  expect(await screen.findByText('Grace Hopper')).toBeTruthy();
});

test('cancelling a booking shows it as cancelled', async () => {
  server.on('GET /bookings/student', ok([booking]));
  server.on('POST /bookings/9/cancel', () => {
    server.on('GET /bookings/student', ok([cancelledBooking('STUDENT')]));
    return ok(cancelledBooking('STUDENT'));
  });
  vi.spyOn(window, 'prompt').mockReturnValue('Ill');
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');
  await user.click(await screen.findByRole('button', { name: 'Cancel booking' }));

  expect(await screen.findByText('Cancelled by you')).toBeTruthy();
  expect(screen.getByText('Booking cancelled')).toBeTruthy();
});

test('bookings that cannot be refreshed stay on screen with a warning', async () => {
  server.on('GET /bookings/student', ok([booking]));
  server.on('POST /bookings/9/cancel', () => {
    server.on('GET /bookings/student', fails());
    return ok(cancelledBooking('STUDENT'));
  });
  vi.spyOn(window, 'prompt').mockReturnValue('');
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');
  await user.click(await screen.findByRole('button', { name: 'Cancel booking' }));

  expect((await screen.findByRole('alert')).textContent).toContain('may be out of date');
  expect(screen.getByText('Grace Hopper')).toBeTruthy();
});

const openDialog = async (user = openAppAsStudent()) => {
  await openTab(user, 'Find Mentors');
  await user.click(await screen.findByRole('button', { name: 'Book Session' }));
  return { user, dialog: within(screen.getByRole('dialog')) };
};

test('open times that fail to load offer a retry', async () => {
  server.on('GET /mentors/2/slots', fails());
  const { user, dialog } = await openDialog();

  expect((await dialog.findByRole('alert')).textContent).toContain("couldn't load open times");
  expect(dialog.queryByText(/No open times/)).toBeNull();

  server.on('GET /mentors/2/slots', ok([openSlot]));
  await user.click(dialog.getByRole('button', tryAgain));
  expect(await dialog.findByRole('radio')).toBeTruthy();
});

test('booking a session shows it in My Bookings', async () => {
  server.on('POST /bookings', () => {
    server.on('GET /bookings/student', ok([booking]));
    return ok(booking);
  });
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');
  await screen.findByText(/No bookings yet/);
  const { dialog } = await openDialog(user);
  await user.click(await dialog.findByRole('radio'));
  await user.click(dialog.getByRole('button', { name: 'Book' }));

  expect(await screen.findByText('Session booked!')).toBeTruthy();
  expect(await screen.findByText('Science Hall 101')).toBeTruthy();
  expect(screen.queryByRole('dialog')).toBeNull();
});

test('an empty list that cannot be refreshed is not shown as empty', async () => {
  server.on('POST /bookings', () => {
    server.on('GET /bookings/student', fails());
    return ok(booking);
  });
  const user = openAppAsStudent();
  await openTab(user, 'My Bookings');
  await screen.findByText(/No bookings yet/);
  await openTab(user, 'Find Mentors');
  await user.click(await screen.findByRole('button', { name: 'Book Session' }));
  await user.click(await screen.findByRole('radio'));
  await user.click(screen.getByRole('button', { name: 'Book' }));

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load your bookings");
  expect(screen.queryByText(/No bookings yet/)).toBeNull();
});

test('a time somebody else just took disappears from the open times', async () => {
  server.on('POST /bookings', () => {
    server.on('GET /mentors/2/slots', ok([]));
    return fails(409, 'This session is full');
  });
  const { user, dialog } = await openDialog();
  await user.click(await dialog.findByRole('radio'));
  await user.click(dialog.getByRole('button', { name: 'Book' }));

  expect(await dialog.findByText('This session is full')).toBeTruthy();
  expect(await dialog.findByText('No open times right now.')).toBeTruthy();
});
