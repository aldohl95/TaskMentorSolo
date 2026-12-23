import { cleanup, screen, within } from '@testing-library/react';
import { beforeEach, expect, test, vi } from 'vitest';
import { answerDialog, openAppAsMentor } from '../test/app.tsx';
import { approvedMentor, booking, cancelledBooking, slot, student } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const at = (id: number, day: string, from: string, to: string, more = {}) => ({
  ...slot, slotId: id, capacity: 1, bookedCount: 0, startsAt: `${day}T${from}:00-08:00`, endsAt: `${day}T${to}:00-08:00`, ...more
});

const booked = at(7, '2099-03-02', '10:00', '10:30', { bookedCount: 1 });
const open = at(8, '2099-03-04', '18:00', '18:30');
const nextWeek = at(9, '2099-03-10', '10:00', '10:30');

const onWideScreen = () =>
  vi.stubGlobal('matchMedia', () => ({ matches: true, addEventListener: () => {}, removeEventListener: () => {} }));

beforeEach(() => {
  vi.unstubAllGlobals();
  vi.useFakeTimers({ shouldAdvanceTime: true, now: new Date('2099-03-02T08:00:00-08:00') });
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /availability/slots', ok([booked, open, nextWeek]));
  server.on('GET /bookings/mentor', ok([{ ...booking, studentMsg: 'Is two pages too long?' }]));
});

const openSchedule = async () => {
  const user = openAppAsMentor('/mentor/schedule');
  await screen.findByRole('heading', { name: 'March 2 to 6' });
  return user;
};
const details = () => within(screen.getByRole('region', { name: 'Session details' }));

test('the week shows who booked, what is open, and leaves other weeks out', async () => {
  onWideScreen();
  await openSchedule();
  expect(screen.getByRole('button', { name: /^Monday, Mar 2, 10:00 AM to 10:30 AM.* Ada Lovelace/ })).toBeTruthy();
  expect(screen.getByRole('button', { name: /^Wednesday, Mar 4, 6:00 PM to 6:30 PM.* Open/ })).toBeTruthy();
  expect(screen.queryByRole('button', { name: /Mar 10/ })).toBeNull();
  expect(screen.getByRole('heading', { name: 'Mon 2' })).toBeTruthy();
  expect(screen.queryByRole('heading', { name: 'Sat 7' })).toBeNull();
});

test('choosing a session shows its student, their message and email, and what can be done', async () => {
  onWideScreen();
  const user = await openSchedule();
  await user.click(screen.getByRole('button', { name: /Mar 4/ }));
  expect(details().getByText('Nobody has booked this yet.')).toBeTruthy();

  await user.click(screen.getByRole('button', { name: /Mar 2/ }));
  expect(details().getByText('Ada Lovelace, Resume review')).toBeTruthy();
  expect(details().getByText('“Is two pages too long?”')).toBeTruthy();
  expect(details().getByRole('link', { name: 'ada@test.example' })).toBeTruthy();
  for (const name of ['Shorten hours', 'Move', 'End these hours from here', 'Cancel session']) {
    expect(details().getByRole('button', { name })).toBeTruthy();
  }
});

test('the arrows move between weeks, never before this one, and "This week" returns', async () => {
  const user = await openSchedule();
  expect(screen.getByRole('button', { name: 'Previous week' }).hasAttribute('disabled')).toBe(true);
  await user.click(screen.getByRole('button', { name: 'Next week' }));
  expect(screen.getByRole('heading', { name: 'March 9 to 13' })).toBeTruthy();
  expect(screen.getByRole('button', { name: /Mar 10/ })).toBeTruthy();
  await user.click(screen.getByRole('button', { name: 'Next week' }));
  expect(screen.getByText('No sessions this week.')).toBeTruthy();
  await user.click(screen.getByRole('button', { name: 'This week' }));
  expect(screen.getByRole('heading', { name: 'March 2 to 6' })).toBeTruthy();
});

test('when this week has nothing left, the calendar opens on the next week that has a session', async () => {
  server.on('GET /availability/slots', ok([nextWeek]));
  openAppAsMentor('/mentor/schedule');
  expect(await screen.findByRole('heading', { name: 'March 9 to 13' })).toBeTruthy();
});

test('group, drop-in and cancelled sessions say what they are', async () => {
  const math151 = { courseId: 50, subjectId: 40, subject: 'Math', number: '151' };
  server.on('GET /availability/slots', ok([
    at(1, '2099-03-02', '09:00', '09:30', { capacity: 4, bookedCount: 2 }),
    at(2, '2099-03-02', '11:00', '12:00', { dropIn: true, capacity: 50, checkInCode: 'K7MQ2XPA', coursesOnly: true, courses: [math151] }),
    at(3, '2099-03-02', '13:00', '13:30', { status: 'CANCELLED' }),
    at(7, '2099-03-02', '14:00', '14:30', { capacity: 4, bookedCount: 1 })
  ]));
  const user = await openSchedule();
  expect(screen.getByRole('button', { name: /9:00 AM.* 2 of 4 booked/ })).toBeTruthy();
  expect(screen.getByRole('button', { name: /2:00 PM.* 1 of 4 booked/ })).toBeTruthy();
  await user.click(screen.getByRole('button', { name: /1:00 PM.* Cancelled/ }));
  expect(details().queryByRole('button', { name: 'Move' })).toBeNull();
  await user.click(screen.getByRole('button', { name: /11:00 AM.* Drop-in/ }));
  expect(details().getByText('Drop-in. Check-in code: K7MQ 2XPA')).toBeTruthy();
});

test('cancelling a session needs a reason, says why if refused, and keeps the reason', async () => {
  server.on('POST /availability/slots/7/cancel', fails(409, 'This session starts within the hour'));
  const user = await openSchedule();
  await user.click(details().getByRole('button', { name: 'Cancel session' }));
  const dialog = within(await screen.findByRole('dialog', { name: 'Cancel this session?' }));
  expect(dialog.getByRole('textbox').hasAttribute('required')).toBe(true);
  await user.type(dialog.getByRole('textbox'), 'I am ill');
  await user.click(dialog.getByRole('button', { name: 'Cancel session' }));
  expect((await dialog.findByRole('alert')).textContent).toBe('This session starts within the hour');
  expect(dialog.getByDisplayValue('I am ill')).toBeTruthy();

  server.on('POST /availability/slots/7/cancel', ok({ ...booked, status: 'CANCELLED' }));
  await answerDialog(user, 'Cancel session');
  expect(await screen.findByText('Session cancelled. Its bookings were cancelled too.')).toBeTruthy();
  expect(server.requests('POST /availability/slots/7/cancel').at(-1)?.body).toEqual({ reason: 'I am ill' });
});

test('past and cancelled bookings are listed below the calendar', async () => {
  const past = { ...booking, bookingId: 20, slotId: 90, startsAt: '2099-02-23T10:00:00-08:00', endsAt: '2099-02-23T10:30:00-08:00',
    student: { ...student, firstName: 'Leo', lastName: 'Self' } };
  server.on('GET /bookings/mentor', ok([booking, past, { ...cancelledBooking('STUDENT'), bookingId: 21, cancelReason: 'Exam' }]));
  await openSchedule();
  const list = within(await screen.findByRole('region', { name: 'Past and cancelled bookings' }));
  expect(list.getByText('Leo Self')).toBeTruthy();
  expect(list.getByText('Cancelled by the student')).toBeTruthy();
  expect(list.getAllByRole('listitem')).toHaveLength(2);
});

test('the names stay visible as a count when the bookings fail to load', async () => {
  server.on('GET /bookings/mentor', fails());
  await openSchedule();
  expect(screen.getByRole('button', { name: /10:00 AM.* 1 of 1 booked/ })).toBeTruthy();
  expect(await screen.findByText("We couldn't load your bookings.")).toBeTruthy();
});

test('adding times says what will be published before anything is sent, and keeps the form when leaving it', async () => {
  const user = await openSchedule();
  await user.click(screen.getByRole('button', { name: 'Add open times' }));
  expect(screen.getByText('Fill in the day, times and dates to see what you will publish.')).toBeTruthy();
  await user.selectOptions(screen.getByLabelText('Every *'), 'Tuesday');
  await user.type(screen.getByLabelText('From *'), '14:00');
  await user.type(screen.getByLabelText('To *'), '16:00');
  await user.type(screen.getByLabelText('First date *'), '2099-03-10');
  await user.type(screen.getByLabelText('Last date *'), '2099-03-24');

  expect(screen.getByText('4 sessions every Tuesday')).toBeTruthy();
  expect(screen.getByText('3 weeks, 12 sessions in all.')).toBeTruthy();
  expect(screen.getByText('First on Tuesday, Mar 10. Last on Tuesday, Mar 24.')).toBeTruthy();
  expect(screen.getByRole('button', { name: 'Publish 12 sessions' })).toBeTruthy();
  expect(server.requests('POST /availability')).toEqual([]);

  await user.clear(screen.getByLabelText('To *'));
  await user.type(screen.getByLabelText('To *'), '15:50');
  expect(screen.getByText('These times don’t divide evenly into 30-minute sessions.')).toBeTruthy();
  expect(screen.getByRole('button', { name: 'Publish' })).toBeTruthy();

  await user.click(screen.getByRole('button', { name: 'Back to schedule' }));
  await user.click(screen.getByRole('button', { name: 'Add open times' }));
  expect(screen.getByLabelText<HTMLInputElement>('From *').value).toBe('14:00');
});

const online = { mode: 'ONLINE', building: null, room: null, meetingLink: 'https://meet.example/grace' };

test('every open online session has its meeting link in the details, booked or not', async () => {
  server.on('GET /availability/slots', ok([
    { ...booked, ...online }, { ...open, ...online, meetingLink: 'https://meet.example/later' },
    at(3, '2099-03-05', '13:00', '13:30', { ...online, status: 'CANCELLED' })
  ]));
  const user = await openSchedule();
  expect(details().getByRole('link', { name: 'Join meeting' }).getAttribute('href')).toBe('https://meet.example/grace');
  await user.click(screen.getByRole('button', { name: /Mar 4/ }));
  expect(details().getByRole('link', { name: 'Join meeting' }).getAttribute('href')).toBe('https://meet.example/later');
  await user.click(screen.getByRole('button', { name: /Mar 5/ }));
  expect(details().queryByRole('link', { name: 'Join meeting' })).toBeNull();
});

test('a session that has started can only be cancelled', async () => {
  vi.setSystemTime(new Date('2099-03-02T10:05:00-08:00'));
  await openSchedule();
  expect(details().getByRole('button', { name: 'Cancel session' })).toBeTruthy();
  for (const name of ['Shorten hours', 'Move', 'End these hours from here']) {
    expect(details().queryByRole('button', { name })).toBeNull();
  }
});

test('on a phone the week is a list by day, and on a wide screen a grid of days', async () => {
  const phone = openAppAsMentor('/mentor/schedule');
  expect(await screen.findByRole('heading', { name: 'Monday, Mar 2' })).toBeTruthy();
  expect(screen.queryByRole('heading', { name: 'Mon 2' })).toBeNull();
  expect(phone).toBeTruthy();
  cleanup();

  onWideScreen();
  openAppAsMentor('/mentor/schedule');
  expect(await screen.findByRole('heading', { name: 'Mon 2' })).toBeTruthy();
  expect(screen.queryByRole('heading', { name: 'Monday, Mar 2' })).toBeNull();
});

test.each([
  ['sessions', 'GET /availability/slots'],
  ['profile', 'GET /mentors/profile']
])('when the %s fail to load, everyone who booked is still listed', async (_, route) => {
  server.on(route, fails());
  openAppAsMentor('/mentor/schedule');
  expect(await screen.findByRole('alert')).toBeTruthy();
  const list = within(await screen.findByRole('region', { name: 'Bookings' }));
  expect(await list.findByText('Ada Lovelace')).toBeTruthy();
});
