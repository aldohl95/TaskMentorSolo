import { screen } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { z } from 'zod';
import { openApp, openTab, pressFilter } from '../test/app.tsx';
import { loginAs, waitingMentor } from '../test/data.ts';
import { fails, ok, server, type Reply } from '../test/fakeServer.ts';

const lists = (byStatus: Record<string, Reply>) =>
  server.on('GET /admin/mentors', ({ params }) => byStatus[z.object({ status: z.string() }).parse(params).status] ?? ok([]));

beforeEach(() => lists({ WAITING: ok([waitingMentor]) }));

const openAppAsAdmin = () => openApp(loginAs('ADMIN'));

test('an admin gets the admin page, with who to contact', async () => {
  openAppAsAdmin();

  expect(await screen.findByText('Grace Hopper')).toBeTruthy();
  expect(screen.getByRole('link', { name: 'Mentors' })).toBeTruthy();
  expect(screen.getByText('grace@test.example')).toBeTruthy();
  expect(screen.queryByRole('link', { name: 'Courses and topics' })).toBeNull();
});

test('approving sends the standing on screen and clears the mentor from the list', async () => {
  server.on('POST /admin/mentors/2/approve', () => {
    lists({});
    return ok({ ...waitingMentor, approvalStatus: 'APPROVED' });
  });
  const user = openAppAsAdmin();
  await user.click(await screen.findByRole('button', { name: 'Approve' }));

  expect(await screen.findByText('Nobody is waiting for approval.')).toBeTruthy();
  expect(screen.getByText('Grace Hopper is approved.')).toBeTruthy();
  expect(server.requests('POST /admin/mentors/2/approve')[0]?.body).toEqual({ standing: 'PROFESSIONAL' });
});

test('refusing sends the reason the admin typed', async () => {
  server.on('POST /admin/mentors/2/refuse', () => {
    lists({});
    return ok({ ...waitingMentor, approvalStatus: 'REFUSED', refusalReason: 'Which company?' });
  });
  const user = openAppAsAdmin();
  await user.click(await screen.findByRole('button', { name: 'Refuse' }));
  await user.type(screen.getByLabelText(/the mentor will read this/), 'Which company?');
  await user.click(screen.getByRole('button', { name: 'Send refusal' }));

  expect(await screen.findByText('Nobody is waiting for approval.')).toBeTruthy();
  expect(server.requests('POST /admin/mentors/2/refuse')[0]?.body).toEqual({ reason: 'Which company?' });
});

test('when a standing changed under the admin, they see why and the new standing', async () => {
  server.on('POST /admin/mentors/2/approve', () => {
    lists({ WAITING: ok([{ ...waitingMentor, standing: 'PROFESSOR', department: 'History' }]) });
    return fails(409, 'This mentor changed their standing');
  });
  const user = openAppAsAdmin();
  await user.click(await screen.findByRole('button', { name: 'Approve' }));

  expect(await screen.findByText('This mentor changed their standing')).toBeTruthy();
  expect(await screen.findByText('Professor: History')).toBeTruthy();
});

test('an admin changes the standing of an approved mentor', async () => {
  const approved = { ...waitingMentor, approvalStatus: 'APPROVED' };
  lists({ APPROVED: ok([approved]) });
  server.on('PUT /admin/mentors/2/standing', () => {
    lists({ APPROVED: ok([{ ...approved, standing: 'PROFESSOR', department: 'History' }]) });
    return ok({ ...approved, standing: 'PROFESSOR', department: 'History' });
  });
  const user = openAppAsAdmin();
  await pressFilter(user, 'Approved');
  await user.selectOptions(await screen.findByLabelText('Standing'), 'Professor');
  await user.click(screen.getByRole('button', { name: 'Change standing' }));

  expect(await screen.findByText('Professor: History')).toBeTruthy();
  expect(server.requests('PUT /admin/mentors/2/standing')[0]?.body).toEqual({ standing: 'PROFESSOR' });
});

test('the standing picker follows a change made by another admin', async () => {
  const approved = { ...waitingMentor, approvalStatus: 'APPROVED' };
  lists({ APPROVED: ok([approved]) });
  const user = openAppAsAdmin();
  await pressFilter(user, 'Approved');
  await screen.findByLabelText('Standing');

  lists({ APPROVED: ok([{ ...approved, standing: 'PROFESSOR', department: 'History' }]) });
  await pressFilter(user, 'Waiting');
  await pressFilter(user, 'Approved');
  await screen.findByText('Professor: History');

  expect(screen.getByRole<HTMLSelectElement>('combobox', { name: 'Standing' }).value).toBe('PROFESSOR');
});

test('a list that fails to load offers a retry and never looks empty', async () => {
  server.on('GET /admin/mentors', fails());
  const user = openAppAsAdmin();
  await pressFilter(user, 'Refused');

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load refused mentors");
  expect(screen.queryByText(/No refused mentors/)).toBeNull();

  lists({ REFUSED: ok([{ ...waitingMentor, approvalStatus: 'REFUSED', refusalReason: 'Which company?' }]) });
  await user.click(screen.getByRole('button', { name: 'Try again' }));
  expect(await screen.findByText('Which company?')).toBeTruthy();
});

const approved = { ...waitingMentor, approvalStatus: 'APPROVED' };
const removed = { ...approved, approvalStatus: 'REMOVED', refusalReason: 'Three complaints' };
const adaBooked = {
  bookingId: 9,
  firstName: 'Ada',
  lastName: 'Lovelace',
  email: 'ada@test.example',
  startsAt: '2099-03-02T10:00:00-08:00',
  endsAt: '2099-03-02T10:30:00-08:00'
};

const openApprovedTab = async () => {
  const user = openAppAsAdmin();
  await pressFilter(user, 'Approved');
  return user;
};

const removeFirstMentor = async (user: Awaited<ReturnType<typeof openApprovedTab>>, reason: string) => {
  const [remove] = await screen.findAllByRole('button', { name: 'Remove' });
  if (!remove) throw new Error('No Remove button');
  await user.click(remove);
  await user.type(screen.getByLabelText(/the mentor will read this/), reason);
  await user.click(screen.getByRole('button', { name: 'Remove mentor' }));
};

test('removing a mentor warns first, sends the reason, and lists who to contact until it is closed', async () => {
  lists({ APPROVED: ok([approved]) });
  server.on('POST /admin/mentors/2/remove', () => {
    lists({ REMOVED: ok([removed]) });
    return ok({ mentor: removed, cancelledBookings: [adaBooked] });
  });
  const user = await openApprovedTab();
  await user.click(await screen.findByRole('button', { name: 'Remove' }));
  expect(screen.getByText(/upcoming sessions will be cancelled/)).toBeTruthy();
  expect(screen.getByText(/Students won’t see/)).toBeTruthy();
  await user.type(screen.getByLabelText(/the mentor will read this/), 'Three complaints');
  await user.click(screen.getByRole('button', { name: 'Remove mentor' }));

  expect(await screen.findByText('No approved mentors yet.')).toBeTruthy();
  expect(server.requests('POST /admin/mentors/2/remove')[0]?.body).toEqual({ reason: 'Three complaints' });

  await pressFilter(user, 'Removed');
  expect(await screen.findByText('Three complaints')).toBeTruthy();
  expect(screen.getByText('Ada Lovelace')).toBeTruthy();
  expect(screen.getByText(/They’ve been emailed/)).toBeTruthy();
  expect(screen.queryByText(/nobody has emailed them/)).toBeNull();
  expect(screen.getByRole('link', { name: 'ada@test.example' }).getAttribute('href')).toBe('mailto:ada@test.example');
  expect(screen.getByText(/Monday, Mar 2, 2099, 10:00 AM to 10:30 AM/)).toBeTruthy();

  await openTab(user, 'Hours');
  expect(screen.getByText('Ada Lovelace')).toBeTruthy();

  await user.click(screen.getByRole('button', { name: 'Close list' }));
  expect(screen.queryByText('Ada Lovelace')).toBeNull();
});

test('removing a second mentor keeps the first list of students to contact', async () => {
  const alan = { ...approved, mentorId: 4, firstName: 'Alan', lastName: 'Turing' };
  lists({ APPROVED: ok([approved, alan]) });
  server.on('POST /admin/mentors/2/remove', () => {
    lists({ APPROVED: ok([alan]) });
    return ok({ mentor: removed, cancelledBookings: [adaBooked] });
  });
  server.on('POST /admin/mentors/4/remove', () => {
    lists({});
    return ok({
      mentor: { ...alan, approvalStatus: 'REMOVED', refusalReason: 'Left' },
      cancelledBookings: [{ ...adaBooked, bookingId: 10, firstName: 'Katherine', lastName: 'Johnson' }]
    });
  });
  const user = await openApprovedTab();
  await removeFirstMentor(user, 'Three complaints');
  await screen.findByText('Ada Lovelace');
  await removeFirstMentor(user, 'Left');

  expect(await screen.findByText('Katherine Johnson')).toBeTruthy();
  expect(screen.getByText('Ada Lovelace')).toBeTruthy();
});

test('a waiting count that fails to load says so, even while another filter shows', async () => {
  lists({ WAITING: fails() });
  const user = openAppAsAdmin();
  await pressFilter(user, 'Approved');
  expect(await screen.findByRole('button', { name: 'Waiting (count didn’t load)' })).toBeTruthy();
});

test('the filter says how many mentors are waiting, and drops the number when nobody is', async () => {
  lists({ WAITING: ok([waitingMentor, { ...waitingMentor, mentorId: 8 }]) });
  server.on('POST /admin/mentors/2/approve', () => {
    lists({});
    return ok({ ...waitingMentor, approvalStatus: 'APPROVED' });
  });
  const user = openAppAsAdmin();
  expect(await screen.findByRole('button', { name: 'Waiting (2)' })).toBeTruthy();
  await user.click(screen.getAllByRole('button', { name: 'Approve' })[0] as HTMLElement);
  expect(await screen.findByRole('button', { name: 'Waiting' })).toBeTruthy();
});

test('removing a mentor nobody booked says there is nobody to contact', async () => {
  lists({ APPROVED: ok([approved]) });
  server.on('POST /admin/mentors/2/remove', ok({ mentor: removed, cancelledBookings: [] }));
  const user = await openApprovedTab();
  await removeFirstMentor(user, 'Three complaints');

  expect(await screen.findByText(/Grace Hopper was removed. No students had upcoming bookings/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Close list' })).toBeNull();
});

test('a removal that fails says so and keeps the reason the admin typed', async () => {
  lists({ APPROVED: ok([approved]) });
  server.on('POST /admin/mentors/2/remove', fails(409, 'Only an approved mentor can be removed'));
  const user = await openApprovedTab();
  await removeFirstMentor(user, 'Three complaints');

  expect(await screen.findByText('Only an approved mentor can be removed')).toBeTruthy();
  expect(screen.getByDisplayValue('Three complaints')).toBeTruthy();
});

test('an admin restores a removed mentor', async () => {
  lists({ REMOVED: ok([removed]) });
  server.on('POST /admin/mentors/2/restore', () => {
    lists({ APPROVED: ok([approved]) });
    return ok(approved);
  });
  const user = openAppAsAdmin();
  await pressFilter(user, 'Removed');
  expect(await screen.findByText('Reason for removal:')).toBeTruthy();
  await user.click(screen.getByRole('button', { name: 'Restore' }));

  expect(await screen.findByText('No removed mentors.')).toBeTruthy();
  expect(screen.getByText(/Grace Hopper is a mentor again/)).toBeTruthy();
});

test('a mentor who is also a student says so on their card', async () => {
  lists({ WAITING: ok([{ ...waitingMentor, alsoStudent: true }]) });
  openAppAsAdmin();

  expect(await screen.findByText('Also a student')).toBeTruthy();
});
