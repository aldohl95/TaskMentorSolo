import { screen } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { openAppAsMentor, openAppAsStudent, openTab } from '../test/app.tsx';
import { approvedMentor, booking, mentor, student } from '../test/data.ts';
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
  const user = openAppAsMentor();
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
  const user = openAppAsMentor();
  expect(await screen.findByText(/Waiting for approval/)).toBeTruthy();

  await openTab(user, 'My Tasks');
  expect(await screen.findByText(/add tasks once an admin has approved you/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Create Task' })).toBeNull();

  await openTab(user, 'Availability');
  expect(await screen.findByText(/publish hours once an admin has approved you/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Publish Slots' })).toBeNull();
});

test('a refused mentor sees the reason and can send their profile again', async () => {
  server.on('GET /mentors/profile', ok(refused));
  server.on('PUT /mentors/profile', () => {
    server.on('GET /mentors/profile', ok(waiting));
    return ok(waiting);
  });
  const user = openAppAsMentor();
  expect(await screen.findByText('Which company?')).toBeTruthy();

  await user.click(screen.getByRole('button', { name: 'Save and send again' }));

  expect(await screen.findByText(/Waiting for approval/)).toBeTruthy();
  expect(screen.queryByText('Which company?')).toBeNull();
});

test('a refusal that arrives while the mentor is editing is shown, not wiped', async () => {
  server.on('GET /mentors/profile', ok(waiting));
  const user = openAppAsMentor();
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
  const user = openAppAsMentor();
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
  openAppAsMentor();

  expect(await screen.findByText(/Ask an admin to change it/)).toBeTruthy();
  expect(screen.queryByLabelText('I am a *')).toBeNull();
});

test('a standing changed by an admin is the one saved, even if the page was already open', async () => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  const user = openAppAsMentor();
  await screen.findByLabelText('Company *');
  server.on('GET /mentors/profile', ok({ ...approvedMentor, ...professor }));
  server.on('PUT /mentors/profile', ok({ ...approvedMentor, ...professor }));
  await openTab(user, 'Bookings');
  await openTab(user, 'My Profile');

  await user.type(await screen.findByLabelText('Department *'), 'History');
  await user.click(screen.getByRole('button', { name: 'Save Profile' }));

  await screen.findByText('Profile updated successfully!');
  expect(server.requests('PUT /mentors/profile')[0]?.body).toMatchObject({
    standing: 'PROFESSOR',
    department: 'History'
  });
});

test('students see each mentor’s standing with what fits it', async () => {
  server.on('GET /students/profile', ok(student));
  server.on('GET /mentors/search', ok([
    { ...mentor, mentorId: 1 },
    { ...mentor, ...professor, mentorId: 2 },
    { ...mentor, ...peer, mentorId: 3 }
  ]));
  server.on('GET /bookings/student', ok([{ ...booking, mentor: { ...mentor, ...professor, tasks: null } }]));
  const user = openAppAsStudent();

  await openTab(user, 'Find Mentors');
  expect(await screen.findByText('Professional: Engineer, Navy')).toBeTruthy();
  expect(screen.getByText('Professor: History')).toBeTruthy();
  expect(screen.getByText('Peer: Maths, class of 2027')).toBeTruthy();

  await openTab(user, 'My Bookings');
  expect((await screen.findAllByText('Professor: History')).length).toBe(2);
});
