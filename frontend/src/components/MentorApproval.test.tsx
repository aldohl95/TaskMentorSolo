import { screen, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { answerDialog, openAppAsMentor, openAppAsStudent, openTab } from '../test/app.tsx';
import { approvedMentor, booking, cancelledBooking, directory, mentor, openSlot, slot, ownStudent } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const waiting = { ...approvedMentor, approvalStatus: 'WAITING', tasks: [] };
const refused = { ...waiting, approvalStatus: 'REFUSED', refusalReason: 'Which company?' };
const professor = { standing: 'PROFESSOR', department: 'History', roleTitle: null, company: null };
const peer = { standing: 'STUDENT', major: 'Maths', gradYear: 2027, roleTitle: null, company: null };

beforeEach(() => {
  server.on('GET /bookings/mentor', ok([]));
  server.on('GET /availability/slots', ok([]));
});

test('each standing asks only for its own fields', async () => {
  server.on('GET /mentors/profile', fails(404));
  const user = openAppAsMentor('/mentor/profile');
  const standing = await screen.findByLabelText('I am a *');
  const shown = () =>
    ['Major *', 'Graduation year *', 'Department *', 'Role title *', 'Company *'].filter((label) =>
      screen.queryByLabelText(label)
    );
  expect(shown()).toEqual([]);

  await user.selectOptions(standing, 'Student (shown as Peer)');
  expect(shown()).toEqual(['Major *', 'Graduation year *']);
  await user.selectOptions(standing, 'Professor');
  expect(shown()).toEqual(['Department *']);
  await user.selectOptions(standing, 'Professional');
  expect(shown()).toEqual(['Role title *', 'Company *']);
});

test('a waiting mentor is told so, and why tasks and hours are closed', async () => {
  server.on('GET /mentors/profile', ok(waiting));
  const user = openAppAsMentor('/mentor/profile');
  expect(await screen.findByText(/Waiting for approval/)).toBeTruthy();

  await openTab(user, 'Courses and topics');
  expect(await screen.findByText(/add topics once an admin has approved you/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Add topic' })).toBeNull();

  await openTab(user, 'Schedule');
  expect(await screen.findByText(/publish hours once an admin has approved you/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: /^Publish/ })).toBeNull();
});

test('a refused mentor sees the reason and can send their profile again', async () => {
  server.on('GET /mentors/profile', ok(refused));
  server.on('PUT /mentors/profile', () => {
    server.on('GET /mentors/profile', ok(waiting));
    return ok(waiting);
  });
  const user = openAppAsMentor('/mentor/profile');
  expect(await screen.findByText('Which company?')).toBeTruthy();

  await user.click(screen.getByRole('button', { name: 'Save and send again' }));

  expect(await screen.findByText(/Waiting for approval/)).toBeTruthy();
  expect(screen.queryByText('Which company?')).toBeNull();
});

test('a refusal that arrives while the mentor is editing is shown, not wiped', async () => {
  server.on('GET /mentors/profile', ok(waiting));
  const user = openAppAsMentor('/mentor/profile');
  await screen.findByText(/Waiting for approval/);
  server.on('GET /mentors/profile', ok(refused));
  server.on('PUT /mentors/profile', fails(409, 'An admin has refused your profile'));

  await user.click(screen.getByRole('button', { name: 'Save Profile' }));

  expect(await screen.findByText('Which company?')).toBeTruthy();
  expect(screen.getByText('An admin has refused your profile')).toBeTruthy();

  server.on('PUT /mentors/profile', ok(waiting));
  await user.click(screen.getByRole('button', { name: 'Save and send again' }));
  await screen.findByText('Profile updated successfully!');
  const seen = server.requests('PUT /mentors/profile').map(({ body }) => body);
  expect(seen).toMatchObject([{ refusalReasonSeen: null }, { refusalReasonSeen: 'Which company?' }]);
});

test('what was typed for another standing is not sent', async () => {
  server.on('GET /mentors/profile', ok(waiting));
  server.on('PUT /mentors/profile', ok({ ...waiting, ...professor }));
  const user = openAppAsMentor('/mentor/profile');
  await user.selectOptions(await screen.findByLabelText('I am a *'), 'Student (shown as Peer)');
  await user.type(screen.getByLabelText('Graduation year *'), '27');
  await user.selectOptions(screen.getByLabelText('I am a *'), 'Professor');
  await user.type(screen.getByLabelText('Department *'), 'History');
  await user.click(screen.getByRole('button', { name: 'Save Profile' }));

  await screen.findByText('Profile updated successfully!');
  expect(server.requests('PUT /mentors/profile')[0]?.body).toMatchObject({
    department: 'History',
    gradYear: '',
    company: ''
  });
});

test('an approved mentor cannot pick another standing', async () => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  openAppAsMentor('/mentor/profile');

  expect(await screen.findByText(/Ask an admin to change it/)).toBeTruthy();
  expect(screen.queryByLabelText('I am a *')).toBeNull();
});

test('a standing changed by an admin is the one saved, even if the page was already open', async () => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  const user = openAppAsMentor('/mentor/profile');
  await screen.findByLabelText('Company *');
  server.on('GET /mentors/profile', ok({ ...approvedMentor, ...professor }));
  server.on('PUT /mentors/profile', ok({ ...approvedMentor, ...professor }));
  await openTab(user, 'Schedule');
  await openTab(user, 'My profile');

  await user.type(await screen.findByLabelText('Department *'), 'History');
  await user.click(screen.getByRole('button', { name: 'Save Profile' }));

  await screen.findByText('Profile updated successfully!');
  expect(server.requests('PUT /mentors/profile')[0]?.body).toMatchObject({
    standing: 'PROFESSOR',
    department: 'History'
  });
});

test('students see each mentor’s standing with what fits it', async () => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /mentors/directory', ok(directory(
    { ...mentor, mentorId: 1 },
    { ...mentor, ...professor, mentorId: 2 },
    { ...mentor, ...peer, mentorId: 3 }
  )));
  server.on('GET /bookings/student', ok([{ ...booking, mentor: { ...mentor, ...professor, tasks: null } }]));
  const user = openAppAsStudent();

  await openTab(user, 'Find a tutor');
  const cards = within((await screen.findAllByRole('article'))[0]?.parentElement ?? document.body);
  expect(cards.getByText('Professional: Engineer, Navy')).toBeTruthy();
  expect(cards.getByText('Professor: History')).toBeTruthy();
  expect(cards.getByText('Peer: Maths, class of 2027')).toBeTruthy();

  await openTab(user, 'My bookings');
  expect(within(await screen.findByRole('listitem')).getByText('Professor: History')).toBeTruthy();
});

const removed = { ...approvedMentor, approvalStatus: 'REMOVED', refusalReason: 'Three complaints' };

test('a removed mentor sees why, and can only look at their bookings', async () => {
  server.on('GET /mentors/profile', ok(removed));
  server.on('GET /bookings/mentor', ok([cancelledBooking('ADMIN')]));
  const user = openAppAsMentor('/mentor/profile');
  expect(await screen.findByText('You’ve been removed as a mentor')).toBeTruthy();
  expect(screen.getByText('Three complaints')).toBeTruthy();
  expect(screen.queryByRole('button', { name: /Save/ })).toBeNull();

  await openTab(user, 'Courses and topics');
  expect(await screen.findByText(/can’t add topics/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Add topic' })).toBeNull();

  await openTab(user, 'Schedule');
  expect(await screen.findByText(/can’t publish hours/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: /^Publish/ })).toBeNull();

  await openTab(user, 'Schedule');
  expect(await screen.findByText('Cancelled by an admin')).toBeTruthy();
});

test('a mentor removed while editing their profile is shown why', async () => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  const user = openAppAsMentor('/mentor/profile');
  await screen.findByLabelText('Company *');
  server.on('GET /mentors/profile', ok(removed));
  server.on('PUT /mentors/profile', fails(409, 'You have been removed'));

  await user.click(screen.getByRole('button', { name: 'Save Profile' }));

  expect(await screen.findByText('Three complaints')).toBeTruthy();
  expect(screen.queryByRole('button', { name: /Save/ })).toBeNull();
});

test('a student whose mentor was removed is told only that they are no longer available', async () => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /bookings/student', ok([cancelledBooking('ADMIN')]));
  const user = openAppAsStudent();
  await openTab(user, 'My bookings');

  expect(await screen.findByText('No longer available')).toBeTruthy();
  expect(screen.queryByText(/admin/i)).toBeNull();
});

test('a mentor removed while cancelling a session is told, and Availability closes', async () => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /availability/slots', ok([slot]));
  server.on('POST /availability/slots/7/cancel', () => {
    server.on('GET /mentors/profile', ok(removed));
    return fails(409, 'You have been removed');
  });
  const user = openAppAsMentor();
  await openTab(user, 'Schedule');
  await user.click(await screen.findByRole('button', { name: 'Cancel session' }));
  await answerDialog(user, 'Cancel session', 'Ill');

  expect(await screen.findByText(/can’t publish hours/)).toBeTruthy();
  expect(screen.getByText('You have been removed')).toBeTruthy();
});

test('a mentor removed while publishing hours is told, and Availability closes', async () => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('POST /availability', () => {
    server.on('GET /mentors/profile', ok(removed));
    return fails(409, 'You have been removed');
  });
  const user = openAppAsMentor();
  await openTab(user, 'Schedule');
  await user.click(await screen.findByRole('button', { name: 'Add open times' }));
  await user.type(await screen.findByLabelText('From *'), '10:00');
  await user.type(screen.getByLabelText('To *'), '10:30');
  await user.type(screen.getByLabelText('First date *'), '2099-03-02');
  await user.type(screen.getByLabelText('Last date *'), '2099-03-02');
  await user.type(screen.getByLabelText('Hall *'), 'Science Hall');
  await user.type(screen.getByLabelText('Room *'), '101');
  await user.click(screen.getByRole('button', { name: /^Publish/ }));

  expect(await screen.findByText(/can’t publish hours/)).toBeTruthy();
  expect(screen.getByText('You have been removed')).toBeTruthy();
});

test('a student booking a mentor who was just removed stops being offered their times', async () => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /mentors/directory', ok(directory(mentor)));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /mentors/2/slots', ok([openSlot]));
  server.on('POST /bookings', () => {
    server.on('GET /mentors/directory', ok(directory()));
    server.on('GET /mentors/2/slots', fails(404, 'Mentor not found'));
    return fails(409, 'This session was cancelled');
  });
  const user = openAppAsStudent();
  await openTab(user, 'Find a tutor');
  await user.click(await screen.findByRole('button', { name: /^See times/ }));
  await user.click(await screen.findByRole('radio'));
  await user.click(screen.getByRole('button', { name: 'Book' }));

  expect(await screen.findByText('This session was cancelled')).toBeTruthy();
  expect(await screen.findByText('No open times right now.')).toBeTruthy();
  expect(screen.queryByRole('radio')).toBeNull();
  await user.click(screen.getByRole('button', { name: 'Close' }));
  expect(await screen.findByText('No tutors match. Try another subject or a shorter search.')).toBeTruthy();
});
