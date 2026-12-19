import { act, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { z } from 'zod';
import { openAppAsStudent, openTab } from '../test/app.tsx';
import { booking, mentor, openSlot, student, task, tutoringTask } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const maya = { ...mentor, mentorId: 2, firstName: 'Maya', lastName: 'Tutor', tasks: [task, tutoringTask] };
const leo = { ...mentor, mentorId: 3, firstName: 'Leo', lastName: 'Reviewer' };
const math = { subjectId: 40, name: 'Math', courseNumbers: ['101', '151'] };
const history = { subjectId: 41, name: 'History', courseNumbers: ['9'] };

beforeEach(() => {
  server.on('GET /students/profile', ok(student));
  server.on('GET /bookings/student', ok([]));
  server.on('GET /subjects/tutored', ok([history, math]));
  server.on('GET /mentors/2/slots', ok([openSlot]));
  server.on('GET /mentors/2/profile', ok(maya));
  server.on('GET /mentors/search', ({ params }) =>
    ok(z.object({ subjectId: z.number().optional() }).parse(params).subjectId ? [maya] : [maya, leo])
  );
});

const openFinder = async () => {
  const user = openAppAsStudent();
  await openTab(user, 'Find Mentors');
  await screen.findByText('Leo Reviewer');
  return user;
};

const lastSearch = () => server.requests('GET /mentors/search').at(-1)?.params;

test('choosing a subject shows only its tutors, then offers the courses that have one', async () => {
  const user = await openFinder();
  expect(screen.queryByLabelText('Course')).toBeNull();
  await user.selectOptions(await screen.findByLabelText('Subject'), 'Math');

  await waitFor(() => expect(screen.queryByText('Leo Reviewer')).toBeNull());
  expect(await screen.findByText('Maya Tutor')).toBeTruthy();
  expect(lastSearch()).toEqual({ subjectId: 40 });
  const courses = within(screen.getByLabelText('Course')).getAllByRole('option').map((option) => option.textContent);
  expect(courses).toEqual(['Any course', 'Math 101', 'Math 151']);

  await user.selectOptions(screen.getByLabelText('Course'), 'Math 151');
  await waitFor(() => expect(lastSearch()).toEqual({ subjectId: 40, courseNumber: '151' }));
});

test('changing the subject forgets the course, and the search box still counts', async () => {
  const user = await openFinder();
  await user.selectOptions(await screen.findByLabelText('Subject'), 'Math');
  await user.selectOptions(await screen.findByLabelText('Course'), 'Math 151');
  await user.type(screen.getByPlaceholderText(/Search by name/), 'navy');
  await user.click(screen.getByRole('button', { name: 'Search' }));
  await waitFor(() => expect(lastSearch()).toEqual({ keyword: 'navy', subjectId: 40, courseNumber: '151' }));

  await user.selectOptions(screen.getByLabelText('Subject'), 'History');
  await waitFor(() => expect(lastSearch()).toEqual({ keyword: 'navy', subjectId: 41 }));
});

test('a mentor’s card lists the courses they tutor, in order', async () => {
  const nine = { ...tutoringTask, taskId: 7, course: { courseId: 51, subjectId: 40, subject: 'Math', number: '9' } };
  server.on('GET /mentors/search', ok([{ ...maya, tasks: [tutoringTask, task, nine] }, leo]));
  await openFinder();
  expect(screen.getByText('Tutors: Math 9, Math 151')).toBeTruthy();
});

test('booking from a filtered course has its task already chosen', async () => {
  server.on('POST /bookings', ok({ ...booking, task: tutoringTask }));
  const user = await openFinder();
  await user.selectOptions(await screen.findByLabelText('Subject'), 'Math');
  await user.selectOptions(await screen.findByLabelText('Course'), 'Math 151');
  await waitFor(() => expect(lastSearch()).toEqual({ subjectId: 40, courseNumber: '151' }));
  await user.click(await screen.findByRole('button', { name: 'Book Session' }));
  await user.click(await screen.findByRole('radio'));
  await user.click(screen.getByRole('button', { name: 'Book' }));

  await screen.findByText('Session booked!');
  expect(server.requests('POST /bookings')[0]?.body).toMatchObject({ taskId: 6 });
});

test('a course withdrawn while booking is explained, and no longer offered', async () => {
  server.on('POST /bookings', () => {
    server.on('GET /mentors/2/profile', ok({ ...maya, tasks: [task] }));
    return fails(409, 'This mentor no longer offers that task');
  });
  const user = await openFinder();
  const [bookMaya] = screen.getAllByRole('button', { name: 'Book Session' });
  if (!bookMaya) throw new Error('No Book Session button');
  await user.click(bookMaya);
  await user.selectOptions(screen.getByLabelText('Task (optional)'), 'Tutoring: Math 151');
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
  const [bookMaya] = screen.getAllByRole('button', { name: 'Book Session' });
  if (!bookMaya) throw new Error('No Book Session button');
  await user.click(bookMaya);
  await user.selectOptions(screen.getByLabelText('Task (optional)'), 'Tutoring: Math 151');
  await user.click(await screen.findByRole('radio'));

  server.on('GET /mentors/search', ok([{ ...maya, tasks: [task] }, leo]));
  server.on('GET /mentors/2/profile', ok({ ...maya, tasks: [task] }));
  act(() => {
    window.dispatchEvent(new Event('visibilitychange'));
  });

  expect(await screen.findByText(/Maya no longer offers “Tutoring: Math 151”/)).toBeTruthy();
  expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Book' }).disabled).toBe(true);

  await user.selectOptions(screen.getByLabelText('Task (optional)'), 'Resume review');
  expect(screen.getByRole<HTMLButtonElement>('button', { name: 'Book' }).disabled).toBe(false);
});

test('a withdrawn course stops being offered even when the filter then hides the mentor', async () => {
  server.on('POST /bookings', () => {
    server.on('GET /mentors/search', ok([]));
    server.on('GET /mentors/2/profile', ok({ ...maya, tasks: [task] }));
    return fails(409, 'This mentor no longer offers that task');
  });
  const user = await openFinder();
  await user.selectOptions(await screen.findByLabelText('Subject'), 'Math');
  await user.selectOptions(await screen.findByLabelText('Course'), 'Math 151');
  await waitFor(() => expect(lastSearch()).toEqual({ subjectId: 40, courseNumber: '151' }));
  await user.click(await screen.findByRole('button', { name: 'Book Session' }));
  await user.click(await screen.findByRole('radio'));
  await user.click(screen.getByRole('button', { name: 'Book' }));

  expect(await screen.findByText(/Maya no longer offers “Tutoring: Math 151”/)).toBeTruthy();
  expect(screen.queryByRole('option', { name: 'Tutoring: Math 151' })).toBeNull();
});
