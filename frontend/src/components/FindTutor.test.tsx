import { act, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { z } from 'zod';
import { openAppAsStudent, openTab } from '../test/app.tsx';
import { booking, directory, mentor, openSlot, task, tutoringTask, ownStudent } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const maya = { ...mentor, mentorId: 2, firstName: 'Maya', lastName: 'Tutor', tasks: [task, tutoringTask] };
const leo = { ...mentor, mentorId: 3, firstName: 'Leo', lastName: 'Reviewer' };
const math = { subjectId: 40, name: 'Math', courseNumbers: ['101', '151'] };
const history = { subjectId: 41, name: 'History', courseNumbers: ['9'] };

beforeEach(() => {
  server.on('GET /students/profile', ok(ownStudent));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /subjects/tutored', ok([history, math]));
  server.on('GET /mentors/2/slots', ok([openSlot]));
  server.on('GET /mentors/2/profile', ok(maya));
  server.on('GET /mentors/directory', ({ params }) =>
    ok(z.object({ subjectId: z.number().optional() }).parse(params).subjectId ? directory(maya) : directory(maya, leo))
  );
});

const openFinder = async () => {
  const user = openAppAsStudent();
  await openTab(user, 'Find a tutor');
  await screen.findByText('Leo Reviewer');
  return user;
};

const lastSearch = () => server.requests('GET /mentors/directory').at(-1)?.params;

test('choosing a subject shows only its tutors, then offers the courses that have one', async () => {
  const user = await openFinder();
  expect(screen.queryByLabelText('Course')).toBeNull();
  await user.click(await screen.findByRole('button', { name: 'Math' }));

  await waitFor(() => expect(screen.queryByText('Leo Reviewer')).toBeNull());
  expect(await screen.findByText('Maya Tutor')).toBeTruthy();
  expect(lastSearch()).toEqual({ subjectId: 40, size: 20 });
  const courses = within(screen.getByLabelText('Course')).getAllByRole('option').map((option) => option.textContent);
  expect(courses).toEqual(['Any course', 'Math 101', 'Math 151']);

  await user.selectOptions(screen.getByLabelText('Course'), 'Math 151');
  await waitFor(() => expect(lastSearch()).toEqual({ subjectId: 40, courseNumber: '151', size: 20 }));
});

test('changing the subject forgets the course, and the search box still counts', async () => {
  const user = await openFinder();
  await user.click(await screen.findByRole('button', { name: 'Math' }));
  await user.selectOptions(await screen.findByLabelText('Course'), 'Math 151');
  await user.type(screen.getByRole('searchbox'), 'navy');
  await user.click(screen.getByRole('button', { name: 'Search' }));
  await waitFor(() => expect(lastSearch()).toEqual({ keyword: 'navy', subjectId: 40, courseNumber: '151', size: 20 }));

  await user.click(await screen.findByRole('button', { name: 'History' }));
  await waitFor(() => expect(lastSearch()).toEqual({ keyword: 'navy', subjectId: 41, size: 20 }));
});

test('a mentor’s card lists the courses they tutor, in order', async () => {
  const nine = { ...tutoringTask, taskId: 7, course: { courseId: 51, subjectId: 40, subject: 'Math', number: '9' } };
  server.on('GET /mentors/directory', ok(directory({ ...maya, tasks: [tutoringTask, task, nine] }, leo)));
  await openFinder();
  expect(screen.getByText('Tutors: Math 9, Math 151')).toBeTruthy();
});

test('booking from a filtered course has its task already chosen', async () => {
  server.on('POST /bookings', ok({ ...booking, task: tutoringTask }));
  const user = await openFinder();
  await user.click(await screen.findByRole('button', { name: 'Math' }));
  await user.selectOptions(await screen.findByLabelText('Course'), 'Math 151');
  await waitFor(() => expect(lastSearch()).toEqual({ subjectId: 40, courseNumber: '151', size: 20 }));
  await user.click(await screen.findByRole('button', { name: /^See times/ }));
  await user.click(await screen.findByRole('radio'));
  await user.click(screen.getByRole('button', { name: 'Book' }));

  await screen.findByText("Session booked! We've emailed you the details.");
  expect(server.requests('POST /bookings')[0]?.body).toMatchObject({ taskId: 6 });
});

test('a course withdrawn while booking is explained, and no longer offered', async () => {
  server.on('POST /bookings', () => {
    server.on('GET /mentors/2/profile', ok({ ...maya, tasks: [task] }));
    return fails(409, 'This mentor no longer offers that task');
  });
  const user = await openFinder();
  const [bookMaya] = screen.getAllByRole('button', { name: /^See times/ });
  if (!bookMaya) throw new Error('No Book Session button');
  await user.click(bookMaya);
  await user.selectOptions(screen.getByLabelText('What do you need help with?'), 'Tutoring: Math 151');
  await user.click(await screen.findByRole('radio'));
  await user.click(screen.getByRole('button', { name: 'Book' }));

  expect(await screen.findByText('This mentor no longer offers that task')).toBeTruthy();
  await waitFor(() => expect(screen.queryByRole('option', { name: 'Tutoring: Math 151' })).toBeNull());
  expect(screen.getByRole('option', { name: 'Resume review' })).toBeTruthy();
});

test('subjects that fail to load say so, and mentors still show', async () => {
  server.on('GET /subjects/tutored', fails());
  await openFinder();
  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load subjects");
});

test('a course withdrawn before booking is never silently swapped for no topic', async () => {
  const user = await openFinder();
  const [bookMaya] = screen.getAllByRole('button', { name: /^See times/ });
  if (!bookMaya) throw new Error('No Book Session button');
  await user.click(bookMaya);
  await user.selectOptions(screen.getByLabelText('What do you need help with?'), 'Tutoring: Math 151');
  await user.click(await screen.findByRole('radio'));

  server.on('GET /mentors/directory', ok(directory({ ...maya, tasks: [task] }, leo)));
  server.on('GET /mentors/2/profile', ok({ ...maya, tasks: [task] }));
  act(() => {
    window.dispatchEvent(new Event('visibilitychange'));
  });

  expect(await screen.findByText(/Maya no longer offers “Tutoring: Math 151”/)).toBeTruthy();
  expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Book' }).disabled).toBe(true);

  await user.selectOptions(screen.getByLabelText('What do you need help with?'), 'Resume review');
  expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Book' }).disabled).toBe(false);
});

test('a withdrawn course stops being offered even when the filter then hides the mentor', async () => {
  server.on('POST /bookings', () => {
    server.on('GET /mentors/directory', ok(directory()));
    server.on('GET /mentors/2/profile', ok({ ...maya, tasks: [task] }));
    return fails(409, 'This mentor no longer offers that task');
  });
  const user = await openFinder();
  await user.click(await screen.findByRole('button', { name: 'Math' }));
  await user.selectOptions(await screen.findByLabelText('Course'), 'Math 151');
  await waitFor(() => expect(lastSearch()).toEqual({ subjectId: 40, courseNumber: '151', size: 20 }));
  await user.click(await screen.findByRole('button', { name: /^See times/ }));
  await user.click(await screen.findByRole('radio'));
  await user.click(screen.getByRole('button', { name: 'Book' }));

  expect(await screen.findByText(/Maya no longer offers “Tutoring: Math 151”/)).toBeTruthy();
  expect(screen.queryByRole('option', { name: 'Tutoring: Math 151' })).toBeNull();
});

const math151 = { courseId: 50, subjectId: 40, subject: 'Math', number: '151' };
const only151 = {
  ...openSlot,
  slotId: 8,
  startsAt: '2099-03-03T14:00:00-08:00',
  endsAt: '2099-03-03T14:30:00-08:00',
  coursesOnly: true,
  courses: [math151]
};
const topic = () => screen.getByLabelText('What do you need help with?');
const radios = () => screen.queryAllByRole<HTMLInputElement>('radio');

const bookMaya = async () => {
  const user = await openFinder();
  const [button] = screen.getAllByRole('button', { name: /^See times/ });
  if (!button) throw new Error('No Book Session button');
  await user.click(button);
  return user;
};

test('only times that allow the chosen topic are offered, and one that stops fitting is cleared', async () => {
  server.on('GET /mentors/2/slots', ok([openSlot, only151]));
  server.on('POST /bookings', ok({ ...booking, task: tutoringTask }));
  const user = await bookMaya();
  await waitFor(() => expect(radios()).toHaveLength(1));
  expect(screen.queryByText('Covers Math 151')).toBeNull();

  await user.selectOptions(topic(), 'Tutoring: Math 151');
  expect(radios()).toHaveLength(2);
  await user.click(screen.getByRole('radio', { name: /Covers Math 151/ }));
  await user.selectOptions(topic(), 'Resume review');
  expect(radios()).toHaveLength(1);
  expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Book' }).disabled).toBe(true);

  await user.selectOptions(topic(), 'Tutoring: Math 151');
  expect(radios().some((radio) => radio.checked)).toBe(false);
  await user.click(screen.getByRole('radio', { name: /Covers Math 151/ }));
  await user.click(screen.getByRole('button', { name: 'Book' }));
  await screen.findByText("Session booked! We've emailed you the details.");
  expect(server.requests('POST /bookings')[0]?.body).toMatchObject({ slotId: 8, taskId: 6 });
});

test('when no time allows the topic, the window says so instead of looking empty', async () => {
  const math152 = { ...math151, courseId: 52, number: '152' };
  server.on('GET /mentors/2/slots', ok([{ ...only151, courses: [math152] }]));
  const user = await bookMaya();
  expect(await screen.findByText('These times are only for certain courses. Choose a topic to see them.')).toBeTruthy();

  await user.selectOptions(topic(), 'Tutoring: Math 151');
  expect(screen.getByText('No open times for Math 151 right now.')).toBeTruthy();
  await user.selectOptions(topic(), 'Resume review');
  expect(screen.getByText('No open times for Resume review right now.')).toBeTruthy();
});

test('a list changed while booking is explained, the time goes, and the message stays', async () => {
  server.on('GET /mentors/2/slots', ok([only151]));
  server.on('POST /bookings', () => {
    server.on('GET /mentors/2/slots', ok([{ ...only151, courses: [{ ...math151, courseId: 52, number: '152' }] }]));
    return fails(409, "This session doesn't cover that. Choose another time or topic");
  });
  const user = await bookMaya();
  await user.selectOptions(topic(), 'Tutoring: Math 151');
  await user.click(await screen.findByRole('radio'));
  await user.type(screen.getByLabelText('Message (optional)'), 'Limits');
  await user.click(screen.getByRole('button', { name: 'Book' }));

  expect(await screen.findByText(/This session doesn't cover that/)).toBeTruthy();
  expect(await screen.findByText('No open times for Math 151 right now.')).toBeTruthy();
  expect(screen.getByDisplayValue('Limits')).toBeTruthy();
});

test('a chosen time cannot be booked once its list changes while the window is open', async () => {
  const user = await bookMaya();
  await user.click(await screen.findByRole('radio'));
  expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Book' }).disabled).toBe(false);

  server.on('GET /mentors/2/slots', ok([{ ...openSlot, coursesOnly: true, courses: [math151] }]));
  act(() => {
    window.dispatchEvent(new Event('visibilitychange'));
  });

  expect(await screen.findByText('These times are only for certain courses. Choose a topic to see them.')).toBeTruthy();
  expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Book' }).disabled).toBe(true);

  await user.selectOptions(topic(), 'Tutoring: Math 151');
  expect(radios().map((radio) => radio.checked)).toEqual([false]);
});

test('the window says clashing times are left out, and when only some times need a topic', async () => {
  const SOME = 'Some times are only for certain courses. Choose a topic to see them.';
  server.on('GET /mentors/2/slots', ok([openSlot, only151]));
  const user = await bookMaya();
  expect(await screen.findByText(SOME)).toBeTruthy();
  expect(screen.getByText("All times are campus time. Times that clash with your other sessions aren't shown.")).toBeTruthy();

  await user.selectOptions(topic(), 'Resume review');
  expect(radios()).toHaveLength(1);
  expect(screen.queryByText(SOME)).toBeNull();
});

test('when no topic is needed for any time, the window does not ask for one', async () => {
  await bookMaya();
  await screen.findByRole('radio');
  expect(screen.queryByText(/Choose a topic/)).toBeNull();
});
