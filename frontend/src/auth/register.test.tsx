import { screen, within } from '@testing-library/react';
import { beforeEach, expect, test } from 'vitest';
import { agreeToTheNotice, openAppAt } from '../test/app.tsx';
import { fails, ok, server } from '../test/fakeServer.ts';

beforeEach(() => {
  server.on('GET /help', ok({ supportEmail: 'help@college.edu' }));
});

test('sign-up refuses mismatched or short passwords before asking the server', async () => {
  const user = openAppAt('/register');
  await user.type(await screen.findByLabelText('Email address'), 'maya@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-new-password');
  await user.type(screen.getByLabelText('Confirm password'), 'a-different-one');
  await agreeToTheNotice(user);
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
  await agreeToTheNotice(user);
  await user.click(screen.getByRole('button', { name: 'Create account' }));

  await screen.findByText('Email already registered');
  expect(server.requests('POST /auth/register')[0]?.body).toEqual({
    email: 'maya@college.edu',
    password: 'a-new-password',
    role,
    adult: true,
    noticeVersion: 1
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
  await agreeToTheNotice(user);
  await user.click(screen.getByRole('button', { name: 'Create account' }));

  expect((await screen.findByRole('alert')).textContent).toBe(message);
});

const agreement = () => screen.getByRole<HTMLInputElement>('checkbox', { name: /^I have read the notice and agree/ });

test('the agreement unlocks only once the notice is opened, and opening it keeps what was typed', async () => {
  const user = openAppAt('/register');
  await user.type(await screen.findByLabelText('Email address'), 'maya@college.edu');
  expect(screen.getByRole('checkbox', { name: 'I am 18 or older.' })).toHaveProperty('checked', false);
  expect(agreement()).toHaveProperty('disabled', true);

  await user.click(screen.getByRole('button', { name: 'Read the tester privacy notice' }));
  const notice = within(await screen.findByRole('dialog', { name: 'Tester privacy notice' }));
  notice.getByText('Who can see it');
  await notice.findByRole('link', { name: 'help@college.edu' });
  await user.click(notice.getByRole('button', { name: 'Close' }));

  expect(screen.queryByRole('dialog')).toBeNull();
  expect(agreement()).toHaveProperty('disabled', false);
  expect(agreement()).toHaveProperty('checked', false);
  expect(screen.getByLabelText('Email address')).toHaveProperty('value', 'maya@college.edu');
});

test('signing up without opening the notice says to open it, and sends nothing', async () => {
  const user = openAppAt('/register');
  await user.type(await screen.findByLabelText('Email address'), 'maya@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-new-password');
  await user.type(screen.getByLabelText('Confirm password'), 'a-new-password');
  await user.click(screen.getByRole('checkbox', { name: 'I am 18 or older.' }));
  await user.click(screen.getByRole('button', { name: 'Create account' }));

  expect((await screen.findByRole('alert')).textContent).toBe('Read the tester privacy notice and agree to it first.');
  expect(server.requests('POST /auth/register')).toEqual([]);
});

test.each([
  ['I am 18 or older.'],
  [/^I have read the notice and agree/]
])('signing up with "%s" unticked sends nothing', async (unticked) => {
  const user = openAppAt('/register');
  await user.type(await screen.findByLabelText('Email address'), 'maya@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-new-password');
  await user.type(screen.getByLabelText('Confirm password'), 'a-new-password');
  await agreeToTheNotice(user);
  await user.click(screen.getByRole('checkbox', { name: unticked }));
  await user.click(screen.getByRole('button', { name: 'Create account' }));

  expect(server.requests('POST /auth/register')).toEqual([]);
});
