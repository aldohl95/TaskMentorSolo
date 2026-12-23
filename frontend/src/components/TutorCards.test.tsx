import { act, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, expect, test, vi } from 'vitest';
import { z } from 'zod';
import { answerDialog, openAppAsStudent, openTab } from '../test/app.tsx';
import { booking, cancelledBooking, directory, mentor, openSlot, ownStudent } from '../test/data.ts';
import { fails, neverReplies, ok, server } from '../test/fakeServer.ts';

const at = (now: string) => vi.useFakeTimers({ shouldAdvanceTime: true, now: new Date(now) });
const math151 = { courseId: 50, subjectId: 40, subject: 'Math', number: '151' };
const opens = (startsAt: string, courses: unknown[] = []) => ({ startsAt, coursesOnly: courses.length > 0, courses });
const dropIn = {
  slotId: 8,
  startsAt: '2099-03-02T16:00:00-08:00',
  endsAt: '2099-03-02T18:00:00-08:00',
  mode: 'IN_PERSON',
  building: 'Library',
  room: '201',
  meetingLink: null,
  courses: [math151]
};
const card = (lastName: string, times: { nextOpen?: unknown; nextDropIn?: unknown } = {}) => ({
  mentor: { ...mentor, lastName },
  nextOpen: null,
  nextDropIn: null,
  ...times
});
const NO_TIMES = 'No times you can book right now';
const requests = () => server.requests('GET /mentors/directory');

beforeEach(() => {
  at('2099-03-02T12:00:00-08:00');
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /subjects/tutored', ok([{ subjectId: 40, name: 'Math', courseNumbers: ['151'] }]));
});

const showing = (...tutors: unknown[]) => server.on('GET /mentors/directory', ok({ tutors, more: false }));
test.each([
  ['2099-03-02T15:30:00-08:00', 'Next open: Today, 3:30 PM'],
  ['2099-03-03T09:00:00-08:00', 'Next open: Tomorrow, 9:00 AM'],
  ['2099-03-09T09:00:00-07:00', 'Next open: Monday, Mar 9, 9:00 AM']
])('a tutor whose next open time is %s says "%s"', async (startsAt, line) => {
  showing(card('Hopper', { nextOpen: opens(startsAt) }));
  openAppAsStudent('/find');
  expect(await screen.findByText(line)).toBeTruthy();
  expect(screen.getByText('All times are campus time.')).toBeTruthy();
  expect(screen.queryByText(NO_TIMES)).toBeNull();
});

test('a time limited to certain courses names them, until a course is chosen', async () => {
  showing(card('Hopper', { nextOpen: opens('2099-03-02T15:30:00-08:00', [math151]) }));
  const user = openAppAsStudent('/find');
  expect(await screen.findByText('Next open: Today, 3:30 PM (Math 151 only)')).toBeTruthy();

  await user.click(await screen.findByRole('button', { name: 'Math' }));
  await user.selectOptions(await screen.findByLabelText('Course'), 'Math 151');
  expect(await screen.findByText('Next open: Today, 3:30 PM')).toBeTruthy();
});

test('drop-ins have their own line, with where they are, and say when one is under way', async () => {
  showing(
    card('Soon', { nextDropIn: dropIn }),
    card('Now', { nextDropIn: { ...dropIn, startsAt: '2099-03-02T11:00:00-08:00' } }),
    card('Online', { nextDropIn: { ...dropIn, mode: 'ONLINE', building: null, room: null, meetingLink: 'https://meet.example/grace' } })
  );
  openAppAsStudent('/find');
  expect(await screen.findByText('Next drop-in: Today, 4:00 PM to 6:00 PM, Library 201 (Math 151)')).toBeTruthy();
  expect(screen.getByText('Drop-in on now, until 6:00 PM, Library 201 (Math 151)')).toBeTruthy();
  expect(screen.getByText('Next drop-in: Today, 4:00 PM to 6:00 PM, online (Math 151)')).toBeTruthy();
  expect(screen.queryByText(NO_TIMES)).toBeNull();
});

test('a tutor with neither kind of time still shows, says so, and can be opened', async () => {
  showing(card('Hopper'));
  server.on('GET /mentors/2/slots', ok([]));
  server.on('GET /mentors/2/profile', ok(mentor));
  const user = openAppAsStudent('/find');
  expect(await screen.findByText(NO_TIMES)).toBeTruthy();
  await user.click(screen.getByRole('button', { name: 'See times with Grace Hopper' }));
  expect(await screen.findByText('No open times right now.')).toBeTruthy();
});

test('a time that passes goes away and the list loads again, once, without claiming there are none', async () => {
  at('2099-03-02T15:29:00-08:00');
  showing(card('Hopper', { nextOpen: opens('2099-03-02T15:30:00-08:00') }));
  openAppAsStudent('/find');
  await screen.findByText('Next open: Today, 3:30 PM');
  const before = requests().length;

  await vi.advanceTimersByTimeAsync(90_000);
  await waitFor(() => expect(screen.queryByText('Next open: Today, 3:30 PM')).toBeNull());
  expect(screen.queryByText(NO_TIMES)).toBeNull();
  await vi.advanceTimersByTimeAsync(180_000);
  expect(requests()).toHaveLength(before + 1);
});

test('a drop-in stays until it ends, then the list loads again', async () => {
  at('2099-03-02T17:59:00-08:00');
  showing(card('Hopper', { nextDropIn: dropIn }));
  openAppAsStudent('/find');
  await screen.findByText('Drop-in on now, until 6:00 PM, Library 201 (Math 151)');
  const before = requests().length;

  await vi.advanceTimersByTimeAsync(90_000);
  await waitFor(() => expect(screen.queryByText(/Drop-in on now/)).toBeNull());
  expect(requests()).toHaveLength(before + 1);
});

test('booking a time loads the cards again', async () => {
  showing(card('Hopper', { nextOpen: opens(openSlot.startsAt) }));
  server.on('GET /mentors/2/slots', ok([openSlot]));
  server.on('GET /mentors/2/profile', ok(mentor));
  server.on('POST /bookings', () => {
    showing(card('Hopper', { nextOpen: opens('2099-03-05T09:00:00-08:00') }));
    return ok(booking);
  });
  at('2099-03-01T12:00:00-08:00');
  const user = openAppAsStudent('/find');
  await user.click(await screen.findByRole('button', { name: /^See times/ }));
  await user.click(await screen.findByRole('radio'));
  await user.click(screen.getByRole('button', { name: 'Book' }));
  await screen.findByText(/Session booked!/);

  await user.click(within(screen.getByRole('banner')).getByRole('link', { name: 'Find a tutor' }));
  expect(await screen.findByText('Next open: Thursday, Mar 5, 9:00 AM')).toBeTruthy();
});

test('tutors that fail to load never look like tutors without times, and an empty list that cannot be refreshed is not shown as empty', async () => {
  server.on('GET /mentors/directory', fails());
  const user = openAppAsStudent('/find');
  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load mentors");
  expect(screen.queryByText(NO_TIMES)).toBeNull();

  server.on('GET /mentors/directory', ok(directory()));
  await user.click(screen.getByRole('button', { name: 'Try again' }));
  await screen.findByText(/No tutors match/);
  server.on('GET /mentors/directory', fails());
  await user.click(screen.getByRole('button', { name: 'Search' }));
  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load mentors");
  expect(screen.queryByText(/No tutors match/)).toBeNull();
});

const many = (count: number) =>
  Array.from({ length: count }, (_, index) => ({ ...card(`Tutor${index + 1}`), mentor: { ...mentor, mentorId: 100 + index, lastName: `Tutor${index + 1}` } }));
const sizeOf = (params: unknown) => z.object({ size: z.number() }).parse(params).size;
const havingTutors = (count: number) =>
  server.on('GET /mentors/directory', ({ params }) => ok({ tutors: many(count).slice(0, sizeOf(params)), more: count > sizeOf(params) }));
const cards = () => screen.getAllByRole('article').length;
const lastSize = () => sizeOf(requests().at(-1)?.params);

test('Show more adds the next 20 and goes away at the end, moving the keyboard to the first new tutor', async () => {
  havingTutors(45);
  const user = openAppAsStudent('/find');
  await screen.findByText('Grace Tutor20');
  expect(screen.queryByText('Grace Tutor21')).toBeNull();

  await user.click(screen.getByRole('button', { name: 'Show more' }));
  await screen.findByText('Grace Tutor40');
  expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Show more' }));

  await user.click(screen.getByRole('button', { name: 'Show more' }));
  await screen.findByText('Grace Tutor45');
  expect(screen.queryByRole('button', { name: 'Show more' })).toBeNull();
  expect(document.activeElement).toBe(screen.getByRole('heading', { name: 'Grace Tutor41' }));
});

test('the tutors already there stay while more are loading, and asking twice asks once', async () => {
  havingTutors(45);
  const user = openAppAsStudent('/find');
  await screen.findByText('Grace Tutor20');
  server.on('GET /mentors/directory', neverReplies);
  const before = requests().length;

  await user.click(screen.getByRole('button', { name: 'Show more' }));
  await user.click(await screen.findByRole('button', { name: 'Loading...' }));
  expect(cards()).toBe(20);
  expect(requests()).toHaveLength(before + 1);
});

test('if more cannot be loaded the tutors stay, with a message and another try', async () => {
  havingTutors(25);
  const user = openAppAsStudent('/find');
  await screen.findByText('Grace Tutor20');
  server.on('GET /mentors/directory', fails());

  await user.click(screen.getByRole('button', { name: 'Show more' }));
  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load more tutors");
  expect(cards()).toBe(20);

  havingTutors(25);
  await user.click(screen.getByRole('button', { name: 'Try again' }));
  expect(await screen.findByText('Grace Tutor25')).toBeTruthy();
  expect(screen.queryByRole('alert')).toBeNull();
});

test('a new search, subject or course starts at 20 again', async () => {
  havingTutors(45);
  const user = openAppAsStudent('/find');
  const showMore = async () => {
    await user.click(await screen.findByRole('button', { name: 'Show more' }));
    await waitFor(() => expect(lastSize()).toBe(40));
    await screen.findByText('Grace Tutor40');
  };

  await showMore();
  await user.click(await screen.findByRole('button', { name: 'Math' }));
  await waitFor(() => expect(requests().at(-1)?.params).toEqual({ subjectId: 40, size: 20 }));
  await showMore();
  await user.selectOptions(screen.getByLabelText('Course'), 'Math 151');
  await waitFor(() => expect(requests().at(-1)?.params).toEqual({ subjectId: 40, courseNumber: '151', size: 20 }));
  await showMore();
  await user.type(screen.getByRole('searchbox'), 'navy');
  await user.click(screen.getByRole('button', { name: 'Search' }));
  await waitFor(() => expect(requests().at(-1)?.params).toEqual({ keyword: 'navy', subjectId: 40, courseNumber: '151', size: 20 }));
});

test('at 500 tutors the page says to narrow the search instead of offering more', async () => {
  server.on('GET /mentors/directory', ok({ tutors: many(1), more: true }));
  const user = openAppAsStudent('/find');
  for (let size = 40; size <= 500; size += 20) {
    await user.click(await screen.findByRole('button', { name: 'Show more' }));
    await waitFor(() => expect(lastSize()).toBe(size));
  }
  expect(await screen.findByText('Showing the first 500 tutors. Choose a subject or search to narrow the list.')).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Show more' })).toBeNull();
});

test('coming back to the browser window loads the cards again', async () => {
  showing(card('Hopper', { nextOpen: opens('2099-03-02T15:30:00-08:00') }));
  openAppAsStudent('/find');
  await screen.findByText('Next open: Today, 3:30 PM');
  showing(card('Hopper', { nextOpen: opens('2099-03-02T16:30:00-08:00') }));
  act(() => {
    window.dispatchEvent(new Event('visibilitychange'));
  });
  expect(await screen.findByText('Next open: Today, 4:30 PM')).toBeTruthy();
});

test('after a night on another page, coming back shows the times by the new day', async () => {
  at('2099-03-01T23:00:00-08:00');
  showing(card('Hopper', { nextOpen: opens('2099-03-02T15:30:00-08:00'), nextDropIn: dropIn }));
  const user = openAppAsStudent('/find');
  await screen.findByText('Next open: Tomorrow, 3:30 PM');
  await openTab(user, 'My bookings');
  vi.setSystemTime(new Date('2099-03-02T09:00:00-08:00'));
  await openTab(user, 'Find a tutor');
  expect(await screen.findByText('Next open: Today, 3:30 PM', {}, { timeout: 500 })).toBeTruthy();
});

const heldReply = () => {
  const waiting: ((reply: ReturnType<typeof ok>) => void)[] = [];
  server.on('GET /mentors/directory', () => new Promise((resolve) => waiting.push(resolve)));
  return (body: unknown) => waiting.forEach((resolve) => resolve(ok(body)));
};
const loseFocus = () => {
  if (document.activeElement instanceof HTMLElement) document.activeElement.blur();
};

test('in a browser that does not focus clicked buttons, Show more leaves the page where it is while there are more', async () => {
  havingTutors(45);
  const user = openAppAsStudent('/find');
  await screen.findByText('Grace Tutor20');
  const release = heldReply();
  await user.click(screen.getByRole('button', { name: 'Show more' }));
  loseFocus();
  release({ tutors: many(40), more: true });
  await screen.findByText('Grace Tutor40');
  expect(document.activeElement).toBe(document.body);
});

test('someone who moved on to the search box while more loaded stays there', async () => {
  havingTutors(25);
  const user = openAppAsStudent('/find');
  await screen.findByText('Grace Tutor20');
  const release = heldReply();
  await user.click(screen.getByRole('button', { name: 'Show more' }));
  await user.click(screen.getByRole('searchbox'));
  release({ tutors: many(25), more: false });
  await screen.findByText('Grace Tutor25');
  expect(document.activeElement).toBe(screen.getByRole('searchbox'));
});

test('changing the subject before more tutors arrive does not move the keyboard later', async () => {
  havingTutors(45);
  const user = openAppAsStudent('/find');
  await screen.findByText('Grace Tutor20');
  server.on('GET /mentors/directory', fails());
  await user.click(screen.getByRole('button', { name: 'Show more' }));
  await screen.findByRole('alert');
  const release = heldReply();
  await user.click(await screen.findByRole('button', { name: 'Math' }));
  loseFocus();
  release({ tutors: many(1), more: false });
  await waitFor(() => expect(cards()).toBe(1));
  expect(document.activeElement).toBe(document.body);
});

test('trying again after a failure moves the keyboard to the first new tutor, because its button is gone', async () => {
  havingTutors(45);
  const user = openAppAsStudent('/find');
  await screen.findByText('Grace Tutor20');
  server.on('GET /mentors/directory', fails());
  await user.click(screen.getByRole('button', { name: 'Show more' }));
  await screen.findByRole('alert');
  havingTutors(45);
  await user.click(screen.getByRole('button', { name: 'Try again' }));
  await screen.findByText('Grace Tutor40');
  expect(document.activeElement).toBe(screen.getByRole('heading', { name: 'Grace Tutor21' }));
});

test('cancelling a booking gives its time back on the cards', async () => {
  at('2099-03-01T12:00:00-08:00');
  server.on('GET /bookings/student', ok([{ ...booking, cancelUntil: '2099-03-02T08:00:00-08:00' }]));
  server.on('POST /bookings/9/cancel', () => {
    showing(card('Hopper', { nextOpen: opens(booking.startsAt) }));
    return ok(cancelledBooking('STUDENT'));
  });
  showing(card('Hopper'));
  const user = openAppAsStudent('/find');
  await screen.findByText(NO_TIMES);
  await openTab(user, 'My bookings');
  await user.click(await screen.findByRole('button', { name: 'Cancel booking' }));
  await answerDialog(user, 'Cancel booking');
  await screen.findByText('Booking cancelled');
  await openTab(user, 'Find a tutor');
  expect(await screen.findByText('Next open: Tomorrow, 10:00 AM')).toBeTruthy();
});
