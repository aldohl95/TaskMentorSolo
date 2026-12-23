import { screen } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { z } from 'zod';
import { openApp, openTab, pressFilter } from '../test/app.tsx';
import { course, loginAs, subject, waitingMentor } from '../test/data.ts';
import { fails, ok, server, type Reply } from '../test/fakeServer.ts';

const approvedMentor = { ...waitingMentor, approvalStatus: 'APPROVED' };
const request = {
  ...course,
  mentor: { ...waitingMentor, tasks: null },
  email: 'grace@test.example',
  requestedAt: '2026-12-19T18:00:00Z',
  approvedTutors: 0
};
const adaBooked = {
  bookingId: 9,
  firstName: 'Ada',
  lastName: 'Lovelace',
  email: 'ada@test.example',
  startsAt: '2099-03-02T10:00:00-08:00',
  endsAt: '2099-03-02T10:30:00-08:00'
};

const mentors = (byStatus: Record<string, Reply>) =>
  server.on('GET /admin/mentors', ({ params }) => byStatus[z.object({ status: z.string() }).parse(params).status] ?? ok([]));

beforeEach(() => {
  mentors({});
  server.on('GET /admin/courses', ok([request]));
  server.on('GET /admin/subjects', ok([subject]));
});

const openAdminTab = async (name: string) => {
  const user = openApp(loginAs('ADMIN'));
  await openTab(user, name);
  return user;
};

const openApprovedMentors = async () => {
  const user = openApp(loginAs('ADMIN'));
  await pressFilter(user, 'Approved');
  return user;
};

test('a course request shows who wants it and how many already tutor it', async () => {
  await openAdminTab('Courses');

  expect(await screen.findByRole('heading', { name: 'Math 151' })).toBeTruthy();
  expect(screen.getByText('Grace Hopper')).toBeTruthy();
  expect(screen.getByRole('link', { name: 'grace@test.example' })).toBeTruthy();
  expect(screen.getByText('0 mentors are approved for this course')).toBeTruthy();
});

test('approving a course clears it from the list', async () => {
  server.on('POST /admin/courses/50/approve', () => {
    server.on('GET /admin/courses', ok([]));
    return ok({ ...course, status: 'APPROVED' });
  });
  const user = await openAdminTab('Courses');
  await user.click(await screen.findByRole('button', { name: 'Approve' }));

  expect(await screen.findByText('No courses are waiting for approval.')).toBeTruthy();
  expect(screen.getByText('Grace Hopper is approved for Math 151.')).toBeTruthy();
});

test('refusing a course sends the reason', async () => {
  server.on('POST /admin/courses/50/refuse', () => {
    server.on('GET /admin/courses', ok([]));
    return ok({ ...course, status: 'REFUSED', reason: 'Show your grade' });
  });
  const user = await openAdminTab('Courses');
  await user.click(await screen.findByRole('button', { name: 'Refuse' }));
  await user.type(screen.getByLabelText(/the mentor will read this/), 'Show your grade');
  await user.click(screen.getByRole('button', { name: 'Send refusal' }));

  expect(await screen.findByText('No courses are waiting for approval.')).toBeTruthy();
  expect(server.requests('POST /admin/courses/50/refuse')[0]?.body).toEqual({ reason: 'Show your grade' });
});

test('a waiting mentor’s card lists the courses they want, and approving them brings those to Courses', async () => {
  mentors({ WAITING: ok([{ ...waitingMentor, courses: [course] }]) });
  server.on('GET /admin/courses', ok([]));
  server.on('POST /admin/mentors/2/approve', () => {
    mentors({});
    server.on('GET /admin/courses', ok([request]));
    return ok(approvedMentor);
  });
  const user = openApp(loginAs('ADMIN'));
  expect(await screen.findByText('Math 151')).toBeTruthy();
  await openTab(user, 'Courses');
  await screen.findByText('No courses are waiting for approval.');
  await openTab(user, 'Mentors');
  await user.click(await screen.findByRole('button', { name: 'Approve' }));
  await screen.findByText('Nobody is waiting for approval.');

  await openTab(user, 'Courses');
  expect(await screen.findByRole('heading', { name: 'Math 151' })).toBeTruthy();
});

test('withdrawing a course sends the reason and lists the students to contact', async () => {
  mentors({ APPROVED: ok([{ ...approvedMentor, courses: [{ ...course, status: 'APPROVED' }] }]) });
  server.on('POST /admin/courses/50/withdraw', () => {
    mentors({ APPROVED: ok([approvedMentor]) });
    return ok({ cancelledBookings: [adaBooked] });
  });
  const user = await openApprovedMentors();
  await user.click(await screen.findByRole('button', { name: 'Withdraw Math 151' }));
  expect(screen.getByText(/bookings for Math 151 will be cancelled/)).toBeTruthy();
  await user.type(screen.getByLabelText(/the mentor will read this/), 'Two complaints');
  await user.click(screen.getByRole('button', { name: 'Withdraw course' }));

  expect(await screen.findByText('Ada Lovelace')).toBeTruthy();
  expect(screen.getByText(/Their Math 151 sessions with Grace Hopper/)).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'Withdraw Math 151' })).toBeNull();
  expect(server.requests('POST /admin/courses/50/withdraw')[0]?.body).toEqual({ reason: 'Two complaints' });
});

test('an admin adds a subject', async () => {
  server.on('POST /admin/subjects', () => {
    server.on('GET /admin/subjects', ok([subject, { subjectId: 41, name: 'Chemistry', retired: false }]));
    return ok({ subjectId: 41, name: 'Chemistry', retired: false });
  });
  const user = await openAdminTab('Courses');
  await user.type(await screen.findByLabelText('New subject *'), 'Chemistry');
  await user.click(screen.getByRole('button', { name: 'Add subject' }));

  expect(await screen.findByRole('heading', { name: 'Chemistry' })).toBeTruthy();
  expect(screen.getByLabelText<HTMLInputElement>('New subject *').value).toBe('');
});

test('a duplicate subject is explained, and what was typed stays', async () => {
  server.on('POST /admin/subjects', fails(409, 'That subject is already on the list'));
  const user = await openAdminTab('Courses');
  await user.type(await screen.findByLabelText('New subject *'), 'math');
  await user.click(screen.getByRole('button', { name: 'Add subject' }));

  expect(await screen.findByText('That subject is already on the list')).toBeTruthy();
  expect(screen.getByDisplayValue('math')).toBeTruthy();
});

test('an admin renames a subject and sends only the name', async () => {
  server.on('GET /admin/subjects', ok([{ ...subject, retired: true }]));
  server.on('PUT /admin/subjects/40/name', () => {
    server.on('GET /admin/subjects', ok([{ ...subject, name: 'Mathematics', retired: true }]));
    return ok({ ...subject, name: 'Mathematics', retired: true });
  });
  const user = await openAdminTab('Courses');
  await user.click(await screen.findByRole('button', { name: 'Rename' }));
  const name = screen.getByLabelText('Name *');
  await user.clear(name);
  await user.type(name, 'Mathematics');
  await user.click(screen.getByRole('button', { name: 'Save name' }));

  expect(await screen.findByRole('heading', { name: 'Mathematics' })).toBeTruthy();
  expect(server.requests('PUT /admin/subjects/40/name')[0]?.body).toEqual({ name: 'Mathematics' });
});

test('an admin retires a subject and brings it back, sending only that', async () => {
  server.on('PUT /admin/subjects/40/retired', ({ body }) => {
    const { retired } = z.object({ retired: z.boolean() }).parse(body);
    server.on('GET /admin/subjects', ok([{ ...subject, retired }]));
    return ok({ ...subject, retired });
  });
  const user = await openAdminTab('Courses');
  await user.click(await screen.findByRole('button', { name: 'Retire' }));
  expect(await screen.findByText(/Retired/)).toBeTruthy();

  await user.click(screen.getByRole('button', { name: 'Bring back' }));
  expect(await screen.findByRole('button', { name: 'Retire' })).toBeTruthy();
  expect(server.requests('PUT /admin/subjects/40/retired').map(({ body }) => body)).toEqual([
    { retired: true },
    { retired: false }
  ]);
});

test('a dropped course that kept its bookings can still be withdrawn', async () => {
  mentors({ APPROVED: ok([{ ...approvedMentor, courses: [{ ...course, status: 'DROPPED' }] }]) });
  await openApprovedMentors();

  expect(await screen.findByText('Grace Hopper dropped Math 151 but kept its bookings.')).toBeTruthy();
  expect(screen.getByRole('button', { name: 'Withdraw Math 151' })).toBeTruthy();
});
