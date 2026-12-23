import { screen, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { answerDialog, openAppAsMentor, openTab } from '../test/app.tsx';
import { approvedMentor as mentor, booking, cancelledBooking, slot, task } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

beforeEach(() => {
  server.on('GET /mentors/profile', ok(mentor));
  server.on('GET /bookings/mentor', ok([booking]));
  server.on('GET /availability/slots', ok([slot]));
});

const tryAgain = { name: 'Try again' };

test('a profile that fails to load offers a retry and no form to overwrite it with', async () => {
  server.on('GET /mentors/profile', fails());
  const user = openAppAsMentor('/mentor/profile');

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load your profile");
  expect(screen.queryByRole('button', { name: 'Save Profile' })).toBeNull();

  server.on('GET /mentors/profile', ok(mentor));
  await user.click(screen.getByRole('button', tryAgain));
  expect(await screen.findByDisplayValue('Grace')).toBeTruthy();
});

test('a new mentor with no profile gets a blank form, not an error', async () => {
  server.on('GET /mentors/profile', fails(404));
  openAppAsMentor('/mentor/profile');

  expect(await screen.findByRole('button', { name: 'Save Profile' })).toBeTruthy();
  expect(screen.queryByRole('alert')).toBeNull();
});

test('tasks that fail to load never look like an empty list', async () => {
  server.on('GET /mentors/profile', fails());
  const user = openAppAsMentor();
  await openTab(user, 'Courses and topics');

  expect(await screen.findByText("We couldn't load your topics.")).toBeTruthy();
  expect(screen.queryByText(/No topics yet/)).toBeNull();
});

test('saving a task lists it and keeps unsaved profile edits', async () => {
  const added = { ...task, taskId: 6, title: 'Mock interview' };
  server.on('POST /tasks', () => {
    server.on('GET /mentors/profile', ok({ ...mentor, tasks: [task, added] }));
    return ok(added);
  });
  const user = openAppAsMentor('/mentor/profile');
  await user.type(await screen.findByDisplayValue('Compilers'), ' and ships');

  await openTab(user, 'Courses and topics');
  await user.type(screen.getByPlaceholderText(/Resume Review Session/), 'Mock interview');
  await user.type(screen.getByPlaceholderText(/Describe what/), 'Practice');
  await user.type(screen.getByPlaceholderText('e.g., 30'), '45');
  await user.click(screen.getByRole('button', { name: 'Add topic' }));

  expect(await screen.findByRole('heading', { name: 'Mock interview' })).toBeTruthy();
  expect(screen.getByText('Topic added.')).toBeTruthy();
  expect(server.requests('POST /tasks')[0]?.body).toMatchObject({ title: 'Mock interview', duration: 45 });

  await openTab(user, 'My profile');
  expect(await screen.findByDisplayValue('Compilers and ships')).toBeTruthy();
});

test('editing a task sends the change to that task', async () => {
  server.on('PUT /tasks/5', () => {
    server.on('GET /mentors/profile', ok({ ...mentor, tasks: [{ ...task, title: 'CV review' }] }));
    return ok({ ...task, title: 'CV review' });
  });
  const user = openAppAsMentor();
  await openTab(user, 'Courses and topics');
  await user.click(await screen.findByRole('button', { name: 'Edit' }));
  const title = screen.getByDisplayValue('Resume review');
  await user.clear(title);
  await user.type(title, 'CV review');
  await user.click(screen.getByRole('button', { name: 'Save topic' }));

  expect(await screen.findByRole('heading', { name: 'CV review' })).toBeTruthy();
  expect(screen.getByRole('button', { name: 'Add topic' })).toBeTruthy();
});

test('deleting a task removes it', async () => {
  server.on('DELETE /tasks/5', () => {
    server.on('GET /mentors/profile', ok({ ...mentor, tasks: [] }));
    return { status: 204 };
  });
  const user = openAppAsMentor();
  await openTab(user, 'Courses and topics');
  await user.click(await screen.findByRole('button', { name: 'Delete' }));
  await answerDialog(user, 'Delete topic');

  expect(await screen.findByText(/No topics yet/)).toBeTruthy();
});

test('bookings that fail to load offer a retry and never look like an empty list', async () => {
  server.on('GET /bookings/mentor', fails());
  const user = openAppAsMentor();
  await openTab(user, 'Schedule');

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load your bookings");
  expect(screen.queryByText(/None yet/)).toBeNull();

  server.on('GET /bookings/mentor', ok([cancelledBooking('STUDENT')]));
  await user.click(screen.getByRole('button', tryAgain));
  expect(await screen.findByText('Ada Lovelace')).toBeTruthy();
});

test('slots that fail to load offer a retry and never look like an empty list', async () => {
  server.on('GET /availability/slots', fails());
  const user = openAppAsMentor();
  await openTab(user, 'Schedule');

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load your sessions");
  expect(screen.queryByText(/No sessions this week/)).toBeNull();

  server.on('GET /availability/slots', ok([slot]));
  await user.click(screen.getByRole('button', tryAgain));
  expect(within(await screen.findByRole('region', { name: 'Session details' })).getByText('1 of 2 booked')).toBeTruthy();
});

test('publishing hours lists the new slots', async () => {
  server.on('GET /availability/slots', ok([]));
  server.on('POST /availability', () => {
    server.on('GET /availability/slots', ok([slot]));
    return ok({ ruleId: 1, slots: [slot] });
  });
  const user = openAppAsMentor();
  await openTab(user, 'Schedule');
  await screen.findByText('No sessions this week.');
  await user.click(await screen.findByRole('button', { name: 'Add open times' }));
  await user.type(screen.getByLabelText('From *'), '10:00');
  await user.type(screen.getByLabelText('To *'), '10:30');
  await user.type(screen.getByLabelText('First date *'), '2099-03-02');
  await user.type(screen.getByLabelText('Last date *'), '2099-03-02');
  await user.type(screen.getByLabelText('Hall *'), 'Science Hall');
  await user.type(screen.getByLabelText('Room *'), '101');
  await user.click(screen.getByRole('button', { name: /^Publish/ }));

  expect(await screen.findByText('Published 1 session.')).toBeTruthy();
  expect(within(await screen.findByRole('region', { name: 'Session details' })).getByText('1 of 2 booked')).toBeTruthy();
});

test('cancelling a session updates both the slots and the bookings', async () => {
  server.on('POST /availability/slots/7/cancel', () => {
    server.on('GET /availability/slots', ok([{ ...slot, status: 'CANCELLED' }]));
    server.on('GET /bookings/mentor', ok([cancelledBooking('MENTOR')]));
    return ok({ ...slot, status: 'CANCELLED' });
  });
  const user = openAppAsMentor();
  await openTab(user, 'Schedule');
  await user.click(await screen.findByRole('button', { name: 'Cancel session' }));
  await answerDialog(user, 'Cancel session', 'Ill');

  await screen.findByText('Session cancelled. Its bookings were cancelled too.');
  expect(within(screen.getByRole('region', { name: 'Session details' })).getByText('Cancelled')).toBeTruthy();
  expect(await screen.findByText('Cancelled by you')).toBeTruthy();
});

test('tasks that cannot be refreshed are not shown as an empty list', async () => {
  server.on('GET /mentors/profile', ok({ ...mentor, tasks: [] }));
  server.on('POST /tasks', () => {
    server.on('GET /mentors/profile', fails());
    return ok(task);
  });
  const user = openAppAsMentor();
  await openTab(user, 'Courses and topics');
  await screen.findByText(/No topics yet/);
  await user.type(screen.getByPlaceholderText(/Resume Review Session/), 'Resume review');
  await user.type(screen.getByPlaceholderText(/Describe what/), 'We read it together');
  await user.type(screen.getByPlaceholderText('e.g., 30'), '30');
  await user.click(screen.getByRole('button', { name: 'Add topic' }));

  expect(await screen.findByText("We couldn't refresh your topics, so this may be out of date.")).toBeTruthy();
  expect(screen.queryByText(/No topics yet/)).toBeNull();
});

test('saving the profile sends the edits and confirms', async () => {
  server.on('PUT /mentors/profile', ok({ ...mentor, bio: 'Compilers and ships' }));
  const user = openAppAsMentor('/mentor/profile');
  await user.type(await screen.findByDisplayValue('Compilers'), ' and ships');
  await user.click(screen.getByRole('button', { name: 'Save Profile' }));

  expect(await screen.findByText('Profile updated successfully!')).toBeTruthy();
  expect(server.requests('PUT /mentors/profile')[0]?.body).toMatchObject({ bio: 'Compilers and ships' });
});
