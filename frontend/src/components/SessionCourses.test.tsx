import { screen, waitFor } from '@testing-library/react';
import { beforeEach, expect, test, vi } from 'vitest';
import { openAppAsMentor, openTab } from '../test/app.tsx';
import { approvedMentor, slot, task, tutoringTask } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const math151 = { courseId: 50, subjectId: 40, subject: 'Math', number: '151' };
const math152 = { ...math151, courseId: 52, number: '152' };
const tutor = {
  ...approvedMentor,
  tasks: [task, tutoringTask, { ...tutoringTask, taskId: 7, title: 'Tutoring: Math 152', course: math152 }]
};
const UNCOVERED = 'GET /availability/slots/7/topics/uncovered';
const CHANGE = 'PUT /availability/slots/7/topics';
const none = { bookingIds: [], tooSoonToCancel: 0 };

beforeEach(() => {
  server.on('GET /mentors/profile', ok(tutor));
  server.on('GET /availability/slots', ok([slot]));
  server.on(UNCOVERED, ok(none));
});

const openHours = async () => {
  const user = openAppAsMentor();
  await openTab(user, 'Schedule');
  await screen.findByText('Past and cancelled bookings');
  return user;
};

const openAdding = async () => {
  const user = await openHours();
  await user.click(await screen.findByRole('button', { name: 'Add open times' }));
  return user;
};

const fillHours = async (user: Awaited<ReturnType<typeof openHours>>) => {
  await user.type(screen.getByLabelText('From *'), '10:00');
  await user.type(screen.getByLabelText('To *'), '10:30');
  await user.type(screen.getByLabelText('First date *'), '2099-03-02');
  await user.type(screen.getByLabelText('Last date *'), '2099-03-02');
  await user.type(screen.getByLabelText('Hall *'), 'Science Hall');
  await user.type(screen.getByLabelText('Room *'), '101');
};

const openChange = async () => {
  const user = await openHours();
  await user.click(await screen.findByRole('button', { name: 'Change courses' }));
  return user;
};

const save = () => screen.getByRole<HTMLButtonElement>('button', { name: 'Save courses' });
const sent = () => server.requests(CHANGE).map(({ body }) => body);

test('publishing group hours can limit them to chosen courses, and one-on-one hours cannot', async () => {
  server.on('POST /availability', ok({ ruleId: 1, slots: [slot] }));
  const user = await openAdding();
  expect(screen.queryByRole('radio', { name: 'Only these courses' })).toBeNull();
  await fillHours(user);
  const seats = screen.getByLabelText('Students per session *');
  await user.clear(seats);
  await user.type(seats, '5');

  expect(screen.getByRole<HTMLInputElement>('radio', { name: 'Any topic' }).checked).toBe(true);
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  const publish = screen.getByRole<HTMLButtonElement>('button', { name: /^Publish/ });
  expect(publish.disabled).toBe(true);
  await user.click(screen.getByRole('checkbox', { name: 'Math 152' }));
  await user.click(publish);

  await screen.findByText('Published 1 session.');
  expect(server.requests('POST /availability')[0]?.body).toMatchObject({ capacity: 5, courseIds: [52] });
});

test('a choice of courses is not sent once the hours become one-on-one', async () => {
  server.on('POST /availability', ok({ ruleId: 1, slots: [slot] }));
  const user = await openAdding();
  const seats = screen.getByLabelText('Students per session *');
  await user.clear(seats);
  await user.type(seats, '5');
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 152' }));
  await user.clear(seats);
  await user.type(seats, '1');
  await fillHours(user);
  await user.click(screen.getByRole('button', { name: /^Publish/ }));

  await screen.findByText('Published 1 session.');
  expect(server.requests('POST /availability')[0]?.body).toMatchObject({ capacity: 1, courseIds: null });
});

test('changing later sessions warns that special weeks are replaced, and sends the choice', async () => {
  server.on(CHANGE, () => {
    server.on('GET /availability/slots', ok([{ ...slot, coursesOnly: true, courses: [math151] }]));
    return ok({ changedSessions: 9, cancelledBookings: 0, keptBookings: 0 });
  });
  const user = await openChange();
  expect(screen.queryByText(/replaces any courses/)).toBeNull();
  await user.selectOptions(screen.getByLabelText('Change'), 'This and all later sessions from the same weekly hours');
  expect(screen.getByText(/replaces any courses/)).toBeTruthy();
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  expect(save().disabled).toBe(true);
  await user.click(screen.getByRole('checkbox', { name: 'Math 151' }));
  await waitFor(() => expect(save().disabled).toBe(false));
  await user.click(save());

  expect(await screen.findByText('9 sessions changed.')).toBeTruthy();
  expect(await screen.findByText('Only Math 151')).toBeTruthy();
  expect(server.requests(UNCOVERED)[0]?.params).toEqual({ scope: 'LATER', courseIds: '50' });
  expect(sent()).toEqual([{ scope: 'LATER', courseIds: [50], seenBookingIds: [], cancelReason: null }]);
});

test('bookings the list does not cover are kept unless the mentor cancels them with a reason', async () => {
  server.on(UNCOVERED, ok({ bookingIds: [9, 10], tooSoonToCancel: 1 }));
  server.on(CHANGE, ok({ changedSessions: 1, cancelledBookings: 1, keptBookings: 1 }));
  const user = await openChange();
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 151' }));
  expect(await screen.findByText('2 bookings aren’t for these courses.')).toBeTruthy();
  expect(screen.getByRole<HTMLInputElement>('radio', { name: /^Keep them/ }).checked).toBe(true);
  expect(screen.queryByLabelText(/your students will read this/)).toBeNull();

  await user.click(screen.getByRole('radio', { name: /^Cancel them, except 1 starting too soon/ }));
  await user.type(screen.getByLabelText(/your students will read this/), 'Midterm week');
  await user.click(save());

  expect(
    await screen.findByText('1 session changed. 1 booking was cancelled. 1 booking goes ahead as planned.')
  ).toBeTruthy();
  expect(sent()).toEqual([
    { scope: 'SESSION', courseIds: [50], seenBookingIds: [9, 10], cancelReason: 'Midterm week' }
  ]);
});

test('a booking that arrives meanwhile is shown before anything is saved', async () => {
  server.on(CHANGE, () => {
    server.on(UNCOVERED, ok({ bookingIds: [9], tooSoonToCancel: 0 }));
    server.on(CHANGE, ok({ changedSessions: 1, cancelledBookings: 0, keptBookings: 1 }));
    return fails(409, 'The bookings for this session just changed. Check them and save again');
  });
  const user = await openChange();
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 151' }));
  await waitFor(() => expect(save().disabled).toBe(false));
  await user.click(save());

  expect(await screen.findByText(/just changed/)).toBeTruthy();
  expect(await screen.findByText('1 booking isn’t for these courses.')).toBeTruthy();
  await user.click(save());
  await screen.findByText('1 session changed. 1 booking goes ahead as planned.');
  expect(sent().at(-1)).toMatchObject({ seenBookingIds: [9], cancelReason: null });
});

test('nothing can be saved until the affected bookings are known', async () => {
  server.on(UNCOVERED, fails());
  const user = await openChange();
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 151' }));

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load the affected bookings");
  expect(save().disabled).toBe(true);
});

test('a paused session says why, and can be opened to any topic even with no courses left', async () => {
  server.on('GET /mentors/profile', ok({ ...tutor, tasks: [task] }));
  server.on('GET /availability/slots', ok([{ ...slot, coursesOnly: true, courses: [] }]));
  server.on(CHANGE, () => {
    server.on('GET /availability/slots', ok([slot]));
    return ok({ changedSessions: 1, cancelledBookings: 0, keptBookings: 0 });
  });
  const user = await openHours();
  expect(await screen.findByText('No courses listed, so students can’t book this')).toBeTruthy();
  await user.click(screen.getByRole('button', { name: 'Change courses' }));
  expect(save().disabled).toBe(true);
  await user.click(screen.getByRole('radio', { name: 'Any topic' }));
  await user.click(save());

  await screen.findByText('1 session changed.');
  expect(sent()).toEqual([{ scope: 'SESSION', courseIds: null, seenBookingIds: [], cancelReason: null }]);
  await waitFor(() => expect(screen.queryByText(/No courses listed/)).toBeNull());
});

test('one-on-one sessions and ones under way cannot be given courses', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true, now: new Date('2099-02-23T10:10:00-08:00') });
  const underWay = { ...slot, slotId: 8, startsAt: '2099-02-23T10:00:00-08:00', endsAt: '2099-02-23T10:30:00-08:00' };
  server.on('GET /availability/slots', ok([underWay, { ...slot, capacity: 1 }]));
  const user = await openHours();
  await screen.findByRole('heading', { name: 'Monday, Feb 23, 2099' });
  expect(screen.queryByRole('button', { name: 'Change courses' })).toBeNull();
  await user.click(screen.getByRole('button', { name: 'Next week' }));
  await screen.findByRole('heading', { name: 'Monday, Mar 2, 2099' });
  expect(screen.queryByRole('button', { name: 'Change courses' })).toBeNull();
});

test('losing the only course while publishing never opens the hours to any topic', async () => {
  server.on('GET /mentors/profile', ok({ ...tutor, tasks: [task, tutoringTask] }));
  server.on('POST /availability', () => {
    server.on('GET /mentors/profile', ok({ ...tutor, tasks: [task] }));
    return fails(409, 'You can only list courses you are approved for');
  });
  const user = await openAdding();
  await fillHours(user);
  const seats = screen.getByLabelText('Students per session *');
  await user.clear(seats);
  await user.type(seats, '5');
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 151' }));
  const publish = screen.getByRole<HTMLButtonElement>('button', { name: /^Publish/ });
  await user.click(publish);

  expect(await screen.findByText(/You have no approved courses to list/)).toBeTruthy();
  expect(publish.disabled).toBe(true);
  await user.click(screen.getByRole('radio', { name: 'Any topic' }));
  expect(publish.disabled).toBe(false);
});

test('a session that started while its form was open says so', async () => {
  server.on(UNCOVERED, fails(409, 'This session has already started'));
  const user = await openChange();
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 151' }));

  expect(await screen.findByText('This session has already started')).toBeTruthy();
  expect(save().disabled).toBe(true);
});

test('choosing to cancel does not carry over to a different set of bookings', async () => {
  server.on(UNCOVERED, ok({ bookingIds: [9], tooSoonToCancel: 0 }));
  const user = await openChange();
  await user.click(screen.getByRole('radio', { name: 'Only these courses' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 151' }));
  await user.click(await screen.findByRole('radio', { name: 'Cancel them' }));
  server.on(UNCOVERED, ok({ bookingIds: [9, 10, 11], tooSoonToCancel: 0 }));
  await user.selectOptions(screen.getByLabelText('Change'), 'This and all later sessions from the same weekly hours');

  await screen.findByText('3 bookings aren’t for these courses.');
  expect(screen.getByRole<HTMLInputElement>('radio', { name: /^Keep them/ }).checked).toBe(true);
  await user.click(screen.getByRole('radio', { name: 'Cancel them' }));
  await user.click(screen.getByRole('checkbox', { name: 'Math 152' }));
  await screen.findByText('3 bookings aren’t for these courses.');
  expect(screen.getByRole<HTMLInputElement>('radio', { name: /^Keep them/ }).checked).toBe(true);
});
