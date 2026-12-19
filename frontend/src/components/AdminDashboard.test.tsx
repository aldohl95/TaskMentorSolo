import { screen } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { z } from 'zod';
import { openApp, openTab } from '../test/app.tsx';
import { loginAs, waitingMentor } from '../test/data.ts';
import { fails, ok, server, type Reply } from '../test/fakeServer.ts';

const lists = (byStatus: Record<string, Reply>) =>
  server.on('GET /admin/mentors', ({ params }) => byStatus[z.object({ status: z.string() }).parse(params).status] ?? ok([]));

beforeEach(() => lists({ WAITING: ok([waitingMentor]) }));

const openAppAsAdmin = () => openApp(loginAs('ADMIN'));

test('an admin gets the admin page, with who to contact', async () => {
  openAppAsAdmin();

  expect(await screen.findByText('Grace Hopper')).toBeTruthy();
  expect(screen.getByText('Admin Dashboard')).toBeTruthy();
  expect(screen.getByText('grace@test.example')).toBeTruthy();
  expect(screen.queryByRole('button', { name: 'My Tasks' })).toBeNull();
});

test('approving sends the standing on screen and clears the mentor from the list', async () => {
  server.on('POST /admin/mentors/2/approve', () => {
    lists({});
    return ok({ ...waitingMentor, approvalStatus: 'APPROVED' });
  });
  const user = openAppAsAdmin();
  await user.click(await screen.findByRole('button', { name: 'Approve' }));

  expect(await screen.findByText('Nobody is waiting for approval.')).toBeTruthy();
  expect(screen.getByText('Grace Hopper is approved.')).toBeTruthy();
  expect(server.requests('POST /admin/mentors/2/approve')[0]?.body).toEqual({ standing: 'PROFESSIONAL' });
});

test('refusing sends the reason the admin typed', async () => {
  server.on('POST /admin/mentors/2/refuse', () => {
    lists({});
    return ok({ ...waitingMentor, approvalStatus: 'REFUSED', refusalReason: 'Which company?' });
  });
  const user = openAppAsAdmin();
  await user.click(await screen.findByRole('button', { name: 'Refuse' }));
  await user.type(screen.getByLabelText(/the mentor will read this/), 'Which company?');
  await user.click(screen.getByRole('button', { name: 'Send refusal' }));

  expect(await screen.findByText('Nobody is waiting for approval.')).toBeTruthy();
  expect(server.requests('POST /admin/mentors/2/refuse')[0]?.body).toEqual({ reason: 'Which company?' });
});

test('when a standing changed under the admin, they see why and the new standing', async () => {
  server.on('POST /admin/mentors/2/approve', () => {
    lists({ WAITING: ok([{ ...waitingMentor, standing: 'PROFESSOR', department: 'History' }]) });
    return fails(409, 'This mentor changed their standing');
  });
  const user = openAppAsAdmin();
  await user.click(await screen.findByRole('button', { name: 'Approve' }));

  expect(await screen.findByText('This mentor changed their standing')).toBeTruthy();
  expect(await screen.findByText('Professor: History')).toBeTruthy();
});

test('an admin changes the standing of an approved mentor', async () => {
  const approved = { ...waitingMentor, approvalStatus: 'APPROVED' };
  lists({ APPROVED: ok([approved]) });
  server.on('PUT /admin/mentors/2/standing', () => {
    lists({ APPROVED: ok([{ ...approved, standing: 'PROFESSOR', department: 'History' }]) });
    return ok({ ...approved, standing: 'PROFESSOR', department: 'History' });
  });
  const user = openAppAsAdmin();
  await openTab(user, 'Approved');
  await user.selectOptions(await screen.findByLabelText('Standing'), 'Professor');
  await user.click(screen.getByRole('button', { name: 'Change standing' }));

  expect(await screen.findByText('Professor: History')).toBeTruthy();
  expect(server.requests('PUT /admin/mentors/2/standing')[0]?.body).toEqual({ standing: 'PROFESSOR' });
});

test('the standing picker follows a change made by another admin', async () => {
  const approved = { ...waitingMentor, approvalStatus: 'APPROVED' };
  lists({ APPROVED: ok([approved]) });
  const user = openAppAsAdmin();
  await openTab(user, 'Approved');
  await screen.findByLabelText('Standing');

  lists({ APPROVED: ok([{ ...approved, standing: 'PROFESSOR', department: 'History' }]) });
  await openTab(user, 'Waiting');
  await openTab(user, 'Approved');
  await screen.findByText('Professor: History');

  expect(screen.getByRole<HTMLSelectElement>('combobox', { name: 'Standing' }).value).toBe('PROFESSOR');
});

test('a list that fails to load offers a retry and never looks empty', async () => {
  server.on('GET /admin/mentors', fails());
  const user = openAppAsAdmin();
  await openTab(user, 'Refused');

  expect((await screen.findByRole('alert')).textContent).toContain("couldn't load refused mentors");
  expect(screen.queryByText(/No refused mentors/)).toBeNull();

  lists({ REFUSED: ok([{ ...waitingMentor, approvalStatus: 'REFUSED', refusalReason: 'Which company?' }]) });
  await user.click(screen.getByRole('button', { name: 'Try again' }));
  expect(await screen.findByText('Which company?')).toBeTruthy();
});
