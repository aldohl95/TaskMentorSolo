import { QueryClientProvider } from '@tanstack/react-query';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from '../App';
import { createQueryClient } from '../api/queryClient.ts';
import { beforeEach, expect, test, vi } from 'vitest';
import { openApp, openAppAsMentor, openAppAsStudent, openTab } from '../test/app.tsx';
import { approvedMentor, cancelledBooking, directory, loginAs, mentor, openSlot, slot, student, task, tutoringTask, ownStudent } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

beforeEach(() => {
  server.on('GET /students/profile', ok({ ...ownStudent, collegeId: '012345678' }));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /mentors/directory', ok(directory()));
});

test('a student sees their college ID, leading zero and all, and can change it', async () => {
  server.on('PUT /students/profile', ({ body }) => ok({ ...student, ...(body as object) }));
  const user = openAppAsStudent('/profile');
  const field = await screen.findByLabelText('College ID (for tutoring)');
  expect((field as HTMLInputElement).value).toBe('012345678');

  await user.clear(field);
  await user.type(field, '987654321');
  await user.click(screen.getByRole('button', { name: 'Save Profile' }));

  await screen.findByText('Profile updated successfully!');
  expect(server.requests('PUT /students/profile')[0]?.body).toMatchObject({ collegeId: '987654321' });
});

const math151 = { courseId: 50, subjectId: 40, subject: 'Math', number: '151' };
const dropIn = { ...slot, slotId: 8, capacity: 50, bookedCount: 0, dropIn: true, checkInCode: 'K7MQ2XPA', coursesOnly: true,
  courses: [math151] };

const openHours = async () => {
  server.on('GET /mentors/profile', ok({ ...approvedMentor, tasks: [task, tutoringTask] }));
  const user = openAppAsMentor();
  await openTab(user, 'Schedule');
  await screen.findByText('Past and cancelled bookings');
  return user;
};

test('marking group hours as drop-in stops asking for seats and sends the choice', async () => {
  server.on('GET /availability/slots', ok([]));
  server.on('POST /availability', ok({ ruleId: 1, slots: [dropIn] }));
  const user = await openHours();
  await user.click(await screen.findByRole('button', { name: 'Add open times' }));
  await user.type(screen.getByLabelText('From *'), '14:00');
  await user.type(screen.getByLabelText('To *'), '15:00');
  await user.type(screen.getByLabelText('First date *'), '2099-03-02');
  await user.type(screen.getByLabelText('Last date *'), '2099-03-02');
  await user.type(screen.getByLabelText('Hall *'), 'Science Hall');
  await user.type(screen.getByLabelText('Room *'), '101');
  const seats = screen.getByLabelText('Students per session *');
  await user.clear(seats);
  await user.type(seats, '5');
  expect(screen.queryByRole('checkbox', { name: /Drop-in/ })).toBeNull();
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 151' }));
  await user.click(screen.getByRole('checkbox', { name: /Drop-in/ }));

  expect(screen.queryByLabelText('Students per session *')).toBeNull();
  await user.click(screen.getByRole('button', { name: /^Publish/ }));
  await screen.findByText('Published 1 session.');
  expect(server.requests('POST /availability')[0]?.body).toMatchObject({ dropIn: true, courseIds: [50] });
});

test('a drop-in shows its check-in code and link instead of a seat count', async () => {
  server.on('GET /availability/slots', ok([dropIn]));
  await openHours();

  expect(await screen.findByText('Drop-in. Check-in code: K7MQ 2XPA')).toBeTruthy();
  expect(screen.getByRole('link', { name: /check-in\/K7MQ2XPA/ }).getAttribute('href')).toBe('/check-in/K7MQ2XPA');
  expect(screen.queryByText(/of 50 booked/)).toBeNull();
});

const checkedIn = { attendanceId: 70, slotId: 8, startsAt: '2099-03-02T10:00:00-08:00', endsAt: '2099-03-02T10:30:00-08:00',
  mentorName: 'Grace Hopper', status: 'CONFIRMED' };
const codeField = () => screen.findByRole('textbox', { name: 'Check-in code' });

test('a student checks in by typing the code their tutor shows', async () => {
  server.on('POST /check-ins', ok(checkedIn));
  const user = openAppAsStudent();
  await openTab(user, 'My bookings');
  await user.type(await codeField(), 'k7mq 2xpa');
  await user.click(screen.getByRole('button', { name: 'Check in' }));

  expect(await screen.findByText("You're checked in to Grace Hopper's session, 10:00 AM to 10:30 AM.")).toBeTruthy();
  expect(server.requests('POST /check-ins')[0]?.body).toEqual({ code: 'k7mq 2xpa' });
});

test('a refused check-in says why and keeps the code', async () => {
  server.on('POST /check-ins', fails(409, 'Check-in opens 15 minutes before the session starts'));
  const user = openAppAsStudent();
  await openTab(user, 'My bookings');
  await user.type(await codeField(), 'K7MQ2XPA');
  await user.click(screen.getByRole('button', { name: 'Check in' }));

  expect(await screen.findByText('Check-in opens 15 minutes before the session starts')).toBeTruthy();
  expect(((await codeField()) as HTMLInputElement).value).toBe('K7MQ2XPA');
});

test('opening the QR link shows the student side with the code filled in, even from the mentor side', async () => {
  localStorage.setItem('side', JSON.stringify({ userId: 30, side: 'MENTOR' }));
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /bookings/mentor', ok([]));
  window.history.replaceState(null, '', '/check-in/K7MQ2XPA');
  openApp({ ...loginAs('MENTOR', { userId: 30 }), roles: ['STUDENT', 'MENTOR'] });

  expect(((await codeField()) as HTMLInputElement).value).toBe('K7MQ2XPA');
  expect(screen.getByRole('link', { name: 'Home' })).toBeTruthy();
});

test('the QR link survives signing in first', async () => {
  server.on('POST /auth/login', ok(loginAs('STUDENT')));
  window.history.replaceState(null, '', '/check-in/K7MQ2XPA');
  render(
    <QueryClientProvider client={createQueryClient()}>
      <App />
    </QueryClientProvider>
  );
  const user = userEvent.setup();
  await user.type(await screen.findByPlaceholderText('you@example.com'), 'ana@test.example');
  await user.type(screen.getByPlaceholderText('Enter your password'), 'secret-pass');
  await user.click(screen.getByRole('button', { name: 'Sign in' }));

  expect(((await codeField()) as HTMLInputElement).value).toBe('K7MQ2XPA');
});

const leoBothRoles = () => ({ ...loginAs('MENTOR', { userId: 30 }), roles: ['STUDENT' as const, 'MENTOR' as const] });

test('a student tutor sent to the student side by a link can still switch back, and signing out forgets the code', async () => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /bookings/mentor', ok([]));
  server.on('GET /availability/slots', ok([]));
  server.on('POST /check-ins', fails(409, "You can't check in to your own session"));
  window.history.replaceState(null, '', '/check-in/K7MQ2XPA');
  const user = openApp(leoBothRoles());
  await user.click(screen.getByRole('button', { name: 'Check in' }));
  await screen.findByText("You can't check in to your own session");

  await user.click(screen.getByRole('button', { name: 'Mentor' }));
  expect(await screen.findByRole('link', { name: 'Today' })).toBeTruthy();

  await user.click(screen.getByRole('button', { name: 'Log out' }));
  expect(sessionStorage.getItem('checkInCode')).toBeNull();
});

test('a drop-in offers only its courses, never any topic, and a paused one hides its code', async () => {
  server.on('GET /availability/slots', ok([{ ...dropIn, courses: [] }]));
  server.on('GET /availability/slots/8/topics/uncovered', ok({ bookingIds: [], tooSoonToCancel: 0 }));
  const user = await openHours();

  expect(await screen.findByText('No courses listed, so students can’t check in')).toBeTruthy();
  expect(screen.queryByText(/Check-in code/)).toBeNull();
  await user.click(screen.getByRole('button', { name: 'Change courses' }));
  expect(screen.queryByRole('radio', { name: 'Any topic' })).toBeNull();
  expect(screen.getByRole('checkbox', { name: 'Math 151' })).toBeTruthy();
});

const offered = {
  slotId: 8,
  startsAt: '2099-03-02T16:00:00-08:00',
  endsAt: '2099-03-02T18:00:00-08:00',
  mode: 'IN_PERSON',
  building: 'Library',
  room: '201',
  meetingLink: null,
  courses: [math151]
};
const HEADING = 'Drop-in hours, no booking needed';

const seeTimes = async () => {
  server.on('GET /mentors/directory', ok(directory(mentor)));
  server.on('GET /mentors/2/profile', ok(mentor));
  const user = openAppAsStudent('/find');
  await user.click(await screen.findByRole('button', { name: /^See times/ }));
  return { user, dialog: within(screen.getByRole('dialog')) };
};

test('the booking window lists the tutor’s next drop-ins, with the room or link and how to check in', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true, now: new Date('2099-03-02T16:30:00-08:00') });
  server.on('GET /mentors/2/slots', ok([openSlot]));
  server.on('GET /mentors/2/drop-ins', ok({ dropIns: [
    offered,
    { ...offered, slotId: 9, startsAt: '2099-03-05T16:00:00-08:00', endsAt: '2099-03-05T17:00:00-08:00', mode: 'ONLINE',
      building: null, room: null, meetingLink: 'https://meet.example/grace' }
  ], more: true }));
  const { dialog } = await seeTimes();

  expect(await dialog.findByRole('heading', { name: HEADING })).toBeTruthy();
  const [now, later] = dialog.getAllByRole('listitem');
  if (!now || !later) throw new Error('Two drop-ins expected');
  expect(within(now).getByText('On now, until 6:00 PM')).toBeTruthy();
  expect(within(now).getByText('Library 201')).toBeTruthy();
  expect(within(now).getByText('Math 151')).toBeTruthy();
  expect(within(now).queryByRole('link')).toBeNull();
  expect(within(later).getByText('Thursday, Mar 5, 4:00 PM to 5:00 PM')).toBeTruthy();
  expect(within(later).getByRole('link', { name: 'Join online' }).getAttribute('href')).toBe('https://meet.example/grace');
  expect(dialog.getByText('To check in, you need your college ID on your profile and the code your tutor shows.')).toBeTruthy();
  expect(dialog.getByText('Showing the next 2.')).toBeTruthy();

  await vi.advanceTimersByTimeAsync(91 * 60_000);
  await waitFor(() => expect(dialog.getAllByRole('listitem')).toHaveLength(1));
});

test('a tutor without drop-ins has no drop-in section', async () => {
  server.on('GET /mentors/2/slots', ok([openSlot]));
  const { dialog } = await seeTimes();
  await dialog.findByRole('radio');
  expect(server.requests('GET /mentors/2/drop-ins')).toHaveLength(1);
  expect(dialog.queryByText(HEADING)).toBeNull();
});

test('drop-ins that fail to load say so, and a time can still be booked', async () => {
  server.on('GET /mentors/2/slots', ok([openSlot]));
  server.on('GET /mentors/2/drop-ins', fails());
  const { user, dialog } = await seeTimes();
  expect((await dialog.findByRole('alert')).textContent).toContain("couldn't load drop-in hours");
  await user.click(await dialog.findByRole('radio'));
  expect(dialog.getByRole<HTMLButtonElement>('button', { name: 'Book' }).disabled).toBe(false);
});

test('open times that fail to load do not hide the drop-ins', async () => {
  server.on('GET /mentors/2/slots', fails());
  server.on('GET /mentors/2/drop-ins', ok({ dropIns: [offered], more: false }));
  const { dialog } = await seeTimes();
  expect((await dialog.findByRole('alert')).textContent).toContain("couldn't load open times");
  expect(await dialog.findByText('Library 201')).toBeTruthy();
  expect(dialog.queryByText(/Showing the next/)).toBeNull();
});

test('the publish form says students can see the link, only for an online drop-in', async () => {
  const LINK_SEEN = 'Students can see this meeting link without booking.';
  const user = await openHours();
  await user.click(await screen.findByRole('button', { name: 'Add open times' }));
  await user.selectOptions(screen.getByLabelText('Meeting type *'), 'Online');
  const seats = screen.getByLabelText('Students per session *');
  await user.clear(seats);
  await user.type(seats, '5');
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 151' }));
  expect(screen.queryByText(LINK_SEEN)).toBeNull();
  await user.click(screen.getByRole('checkbox', { name: /Drop-in/ }));
  expect(screen.getByText(LINK_SEEN)).toBeTruthy();
  await user.selectOptions(screen.getByLabelText('Meeting type *'), 'In person');
  expect(screen.queryByText(LINK_SEEN)).toBeNull();
});

test('when a drop-in ends while the window is open, the next ones load', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true, now: new Date('2099-03-02T17:59:00-08:00') });
  server.on('GET /mentors/2/slots', ok([]));
  server.on('GET /mentors/2/drop-ins', ok({ dropIns: [offered], more: true }));
  const { dialog } = await seeTimes();
  await dialog.findByText('On now, until 6:00 PM');
  server.on('GET /mentors/2/drop-ins', ok({ dropIns: [{ ...offered, slotId: 9, startsAt: '2099-03-05T16:00:00-08:00',
    endsAt: '2099-03-05T17:00:00-08:00' }], more: false }));

  await vi.advanceTimersByTimeAsync(90_000);
  expect(await dialog.findByText('Thursday, Mar 5, 4:00 PM to 5:00 PM')).toBeTruthy();
  expect(dialog.queryByText(/On now/)).toBeNull();
});

test('a chosen time that passes while the window is open goes away and can no longer be booked', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true, now: new Date('2099-03-02T09:59:00-08:00') });
  server.on('GET /mentors/2/slots', ok([openSlot]));
  const { user, dialog } = await seeTimes();
  await user.click(await dialog.findByRole('radio'));
  const before = server.requests('GET /mentors/2/slots').length;

  await vi.advanceTimersByTimeAsync(90_000);
  await waitFor(() => expect(dialog.queryByRole('radio')).toBeNull());
  expect(dialog.getByRole<HTMLButtonElement>('button', { name: 'Book' }).disabled).toBe(true);
  expect(server.requests('GET /mentors/2/slots')).toHaveLength(before + 1);
});

test('the window for booking another time lists drop-ins too', async () => {
  server.on('GET /bookings/student', ok([{ ...cancelledBooking('MENTOR'), canBookAgain: true }]));
  server.on('GET /mentors/2/slots', ok([]));
  server.on('GET /mentors/2/profile', ok(mentor));
  server.on('GET /mentors/2/drop-ins', ok({ dropIns: [offered], more: false }));
  const user = openAppAsStudent('/bookings');
  await user.click(await screen.findByRole('button', { name: 'Book another time with Grace' }));
  expect(await screen.findByText('Library 201')).toBeTruthy();
});
