import { screen } from '@testing-library/react';
import { expect, test } from 'vitest';
import { openAppAt } from '../test/app.tsx';
import { fails, server } from '../test/fakeServer.ts';

test('sign-up refuses mismatched or short passwords before asking the server', async () => {
  const user = openAppAt('/register');
  await user.type(await screen.findByLabelText('Email address'), 'maya@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-new-password');
  await user.type(screen.getByLabelText('Confirm password'), 'a-different-one');
  await user.click(screen.getByRole('button', { name: 'Create account' }));
  await screen.findByText('Passwords do not match');

  await user.clear(screen.getByLabelText('Password'));
  await user.type(screen.getByLabelText('Password'), 'short');
  await user.clear(screen.getByLabelText('Confirm password'));
  await user.type(screen.getByLabelText('Confirm password'), 'short');
  await user.click(screen.getByRole('button', { name: 'Create account' }));

  await screen.findByText('Password must be at least 12 characters');
  expect(server.requests('POST /auth/register')).toEqual([]);
});

test.each([
  ['Student', 'STUDENT'],
  ['Mentor', 'MENTOR']
])('signing up as a %s sends that account type', async (label, role) => {
  server.on('POST /auth/register', fails(409, 'Email already registered'));
  const user = openAppAt('/register');
  await user.click(await screen.findByRole('radio', { name: label }));
  await user.type(screen.getByLabelText('Email address'), 'maya@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-new-password');
  await user.type(screen.getByLabelText('Confirm password'), 'a-new-password');
  await user.click(screen.getByRole('button', { name: 'Create account' }));

  await screen.findByText('Email already registered');
  expect(server.requests('POST /auth/register')[0]?.body).toEqual({
    email: 'maya@college.edu',
    password: 'a-new-password',
    role
  });
});

test('sign-up starts as a student, so nobody becomes a mentor by accident', async () => {
  openAppAt('/register');
  expect(await screen.findByRole<HTMLInputElement>('radio', { name: 'Student' })).toHaveProperty('checked', true);
});

test('an address from outside the college is told how to ask', async () => {
  const message = 'Sign up with your college email, ending in @college.edu. To join with another address, email help@college.edu.';
  server.on('POST /auth/register', { status: 400, body: { status: 400, detail: 'Validation failed', errors: { email: message } } });
  const user = openAppAt('/register');
  await user.type(await screen.findByLabelText('Email address'), 'kim@elsewhere.org');
  await user.type(screen.getByLabelText('Password'), 'a-new-password');
  await user.type(screen.getByLabelText('Confirm password'), 'a-new-password');
  await user.click(screen.getByRole('button', { name: 'Create account' }));

  expect((await screen.findByRole('alert')).textContent).toBe(message);
});
