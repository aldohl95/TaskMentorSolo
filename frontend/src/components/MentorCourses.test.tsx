import { act, screen, waitFor, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { openAppAsMentor, openTab } from '../test/app.tsx';
import { approvedMentor, course, subject, task, tutoringTask } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const approved = { ...course, status: 'APPROVED' };

beforeEach(() => {
  server.on('GET /mentors/profile', ok(approvedMentor));
  server.on('GET /subjects', ok([subject]));
  server.on('GET /mentors/courses', ok([]));
});

const openCourses = async () => {
  const user = openAppAsMentor();
  await openTab(user, 'Courses and topics');
  return user;
};

test('asking for a course sends it and shows it waiting', async () => {
  server.on('POST /mentors/courses', () => {
    server.on('GET /mentors/courses', ok([course]));
    return ok(course);
  });
  const user = await openCourses();
  await user.selectOptions(await screen.findByLabelText('Subject *'), 'Math');
  await user.type(screen.getByLabelText('Course number *'), '1-51');
  await user.click(screen.getByRole('button', { name: 'Ask for approval' }));

  expect(await screen.findByRole('heading', { name: 'Math 151' })).toBeTruthy();
  expect(screen.getByText('Waiting for approval')).toBeTruthy();
  expect(server.requests('POST /mentors/courses')[0]?.body).toEqual({ subjectId: 40, number: '1-51' });
});

test('a mentor with no saved profile is asked to save one first', async () => {
  server.on('GET /mentors/profile', fails(404));
  await openCourses();
  expect(await screen.findByText(/Save your profile first/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Ask for approval' })).toBeNull();
});

test('a waiting mentor can ask', async () => {
  server.on('GET /mentors/profile', ok({ ...approvedMentor, approvalStatus: 'WAITING' }));
  await openCourses();
  expect(await screen.findByRole('button', { name: 'Ask for approval' })).toBeTruthy();
});

test('a removed mentor is told why the tab is closed', async () => {
  server.on('GET /mentors/profile', ok({ ...approvedMentor, approvalStatus: 'REMOVED', refusalReason: 'Complaints' }));
  await openCourses();
  expect(await screen.findByText(/can’t ask for courses/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Ask for approval' })).toBeNull();
});

test('a refused or withdrawn course shows the reason, and can be asked for again', async () => {
  server.on('GET /mentors/courses', ok([
    { ...course, status: 'REFUSED', reason: 'Show your grade' },
    { ...course, courseId: 51, number: '101', status: 'WITHDRAWN', reason: 'Two complaints' }
  ]));
  server.on('POST /mentors/courses', () => {
    server.on('GET /mentors/courses', ok([course]));
    return ok(course);
  });
  const user = await openCourses();
  expect(await screen.findByText('Show your grade')).toBeTruthy();
  expect(screen.getByText('Two complaints')).toBeTruthy();

  const [askAgain] = screen.getAllByRole('button', { name: 'Ask again' });
  if (!askAgain) throw new Error('No Ask again button');
  await user.click(askAgain);

  expect(await screen.findByText('Waiting for approval')).toBeTruthy();
  expect(server.requests('POST /mentors/courses')[0]?.body).toEqual({ subjectId: 40, number: '151' });
});

test('a waiting request can be cancelled', async () => {
  server.on('GET /mentors/courses', ok([course]));
  server.on('DELETE /mentors/courses/50', () => {
    server.on('GET /mentors/courses', ok([]));
    return { status: 204 };
  });
  const user = await openCourses();
  await user.click(await screen.findByRole('button', { name: 'Cancel request' }));

  expect(await screen.findByText('You haven’t asked for any courses yet.')).toBeTruthy();
});

test('dropping a course with bookings keeps them unless the mentor chooses to cancel', async () => {
  server.on('GET /mentors/courses', ok([{ ...approved, upcomingBookings: 2 }]));
  server.on('POST /mentors/courses/50/drop', () => {
    server.on('GET /mentors/courses', ok([]));
    return ok({ cancelledBookings: 0, keptBookings: 2 });
  });
  const user = await openCourses();
  await user.click(await screen.findByRole('button', { name: 'Drop course' }));
  expect(screen.getByRole<HTMLInputElement>('radio', { name: /Keep/ }).checked).toBe(true);
  await user.click(screen.getByRole('button', { name: 'Drop Math 151' }));

  expect(await screen.findByText('You dropped Math 151. 2 bookings go ahead as planned.')).toBeTruthy();
  expect(server.requests('POST /mentors/courses/50/drop')[0]?.body).toEqual({ keepBookings: true, cancelReason: null });
});

test('cancelling bookings on a dropped course sends the reason and says which were too soon to cancel', async () => {
  server.on('GET /mentors/courses', ok([{ ...approved, upcomingBookings: 2 }]));
  server.on('POST /mentors/courses/50/drop', ok({ cancelledBookings: 1, keptBookings: 1 }));
  const user = await openCourses();
  await user.click(await screen.findByRole('button', { name: 'Drop course' }));
  expect(screen.queryByLabelText(/your students will read this/)).toBeNull();
  await user.click(screen.getByRole('radio', { name: /Cancel/ }));
  await user.type(screen.getByLabelText(/your students will read this/), 'Too busy');
  await user.click(screen.getByRole('button', { name: 'Drop Math 151' }));

  expect(
    await screen.findByText('You dropped Math 151. 1 booking was cancelled. 1 booking goes ahead as planned.')
  ).toBeTruthy();
  expect(server.requests('POST /mentors/courses/50/drop')[0]?.body).toEqual({ keepBookings: false, cancelReason: 'Too busy' });
});

test('dropping a course nobody booked does not ask about bookings', async () => {
  server.on('GET /mentors/courses', ok([approved]));
  const user = await openCourses();
  await user.click(await screen.findByRole('button', { name: 'Drop course' }));

  expect(screen.getByRole('button', { name: 'Drop Math 151' })).toBeTruthy();
  expect(screen.queryByRole('radio')).toBeNull();
});

test('a tutoring task can be described but not renamed, recategorised or deleted', async () => {
  server.on('GET /mentors/profile', ok({ ...approvedMentor, tasks: [tutoringTask] }));
  server.on('PUT /tasks/6', ok({ ...tutoringTask, description: 'Bring homework' }));
  const user = openAppAsMentor();
  await openTab(user, 'Courses and topics');
  expect(await screen.findByText(/Drop the course/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Delete' })).toBeNull();

  await user.click(screen.getByRole('button', { name: 'Edit' }));
  expect(screen.queryByPlaceholderText(/Resume Review Session/)).toBeNull();
  expect(screen.queryByRole('option', { name: 'Mock Interview' })).toBeNull();
  const description = screen.getByPlaceholderText(/Describe what/);
  await user.clear(description);
  await user.type(description, 'Bring homework');
  await user.click(screen.getByRole('button', { name: 'Save topic' }));

  await screen.findByText('Topic saved.');
  expect(server.requests('PUT /tasks/6')[0]?.body).toMatchObject({ description: 'Bring homework', duration: 30 });
});

test('deleting a task says booked sessions go ahead', async () => {
  server.on('GET /mentors/profile', ok({ ...approvedMentor, tasks: [task] }));
  const user = openAppAsMentor();
  await openTab(user, 'Courses and topics');
  await user.click(await screen.findByRole('button', { name: 'Delete' }));

  const dialog = within(await screen.findByRole('dialog'));
  expect(dialog.getByText(/Sessions already booked for it will go ahead/)).toBeTruthy();
  await user.click(dialog.getByRole('button', { name: 'Keep it' }));
  expect(screen.queryByRole('dialog')).toBeNull();
  expect(server.requests('DELETE /tasks/5')).toHaveLength(0);
});

test('a booking that arrives while dropping brings up the choice', async () => {
  server.on('GET /mentors/courses', ok([approved]));
  server.on('POST /mentors/courses/50/drop', () => {
    server.on('GET /mentors/courses', ok([{ ...approved, upcomingBookings: 1 }]));
    return fails(409, 'Students have booked this course');
  });
  const user = await openCourses();
  await user.click(await screen.findByRole('button', { name: 'Drop course' }));
  await user.click(screen.getByRole('button', { name: 'Drop Math 151' }));

  expect(await screen.findByRole('radio', { name: /Keep/ })).toBeTruthy();
  expect(screen.getByText('Students have booked this course')).toBeTruthy();
  expect(server.requests('POST /mentors/courses/50/drop')[0]?.body).toEqual({ keepBookings: false, cancelReason: null });
});

test('no reason is asked for once the last booking is gone', async () => {
  server.on('GET /mentors/courses', ok([{ ...approved, upcomingBookings: 1 }]));
  const user = await openCourses();
  await user.click(await screen.findByRole('button', { name: 'Drop course' }));
  await user.click(screen.getByRole('radio', { name: /Cancel/ }));
  server.on('GET /mentors/courses', ok([approved]));
  act(() => {
    window.dispatchEvent(new Event('visibilitychange'));
  });

  await waitFor(() => expect(screen.queryByRole('radio')).toBeNull());
  expect(screen.queryByLabelText(/your students will read this/)).toBeNull();
});
