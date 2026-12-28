import { act, cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { expect, test } from 'vitest';
import { readLogin } from '../api/session.ts';
import { agreeToTheNotice, openAppAt } from '../test/app.tsx';
import { directory, loginAs } from '../test/data.ts';
import { pendingVerification } from '../utils/pendingVerification';
import { fails, neverReplies, ok, server } from '../test/fakeServer.ts';

const maya = () => loginAs('STUDENT', { email: 'maya@college.edu', emailVerified: false });
const waitingPage = () => screen.findByRole('heading', { name: 'Check your email' });
const dashboard = () => screen.findByRole('link', { name: 'Home' });
const requested = (route: string) => server.requests(route).length;

const studentDashboardLoads = () => {
  server.on('GET /students/profile', fails(404));
  server.on('GET /mentors/directory', ok(directory()));
  server.on('GET /bookings/student', ok([]));
};

const statusIs = (verified: boolean) => server.on('GET /auth/email-verification', ok({ verified }));

test('signing up opens the waiting page, which names the address and loads nothing else', async () => {
  statusIs(false);
  server.on('GET /help', ok({ supportEmail: 'help@college.edu' }));
  server.on('POST /auth/register', { status: 201, body: maya() });
  const user = openAppAt('/register');
  await user.type(await screen.findByLabelText('Email address'), 'maya@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-test-password');
  await user.type(screen.getByLabelText('Confirm password'), 'a-test-password');
  await agreeToTheNotice(user);
  await user.click(screen.getByRole('button', { name: 'Create account' }));

  await waitingPage();
  screen.getByText('maya@college.edu');
  expect(screen.queryByRole('link', { name: 'Home' })).toBeNull();
  expect(requested('GET /students/profile')).toBe(0);
});

test('logging in before verifying opens the waiting page', async () => {
  statusIs(false);
  server.on('POST /auth/login', ok(maya()));
  const user = openAppAt('/login');
  await user.type(await screen.findByLabelText('Email address'), 'maya@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-test-password');
  await user.click(screen.getByRole('button', { name: 'Sign in' }));

  await waitingPage();
});

test('"I\'ve verified" opens the dashboard once it is true, and says so when it is not', async () => {
  statusIs(false);
  studentDashboardLoads();
  const user = openAppAt('/dashboard', maya());
  await waitingPage();

  await user.click(screen.getByRole('button', { name: "I've verified" }));
  await screen.findByText('Not verified yet. Open the link in the email first.');

  statusIs(true);
  await user.click(screen.getByRole('button', { name: "I've verified" }));
  await dashboard();
  expect(readLogin()?.emailVerified).toBe(true);
});

test('coming back to the page checks by itself, quietly when nothing has changed', async () => {
  statusIs(false);
  studentDashboardLoads();
  openAppAt('/dashboard', maya());
  await waitingPage();
  await waitFor(() => expect(requested('GET /auth/email-verification')).toBe(1));
  await act(async () => {});

  fireEvent.focus(window);
  await waitFor(() => expect(requested('GET /auth/email-verification')).toBe(2));
  await act(async () => {});
  expect(screen.queryByText('Not verified yet. Open the link in the email first.')).toBeNull();

  statusIs(true);
  fireEvent(document, new Event('visibilitychange', { bubbles: true }));
  await dashboard();
});

test('opening the app again after verifying on another device goes straight to the dashboard', async () => {
  statusIs(true);
  studentDashboardLoads();
  openAppAt('/dashboard', maya());

  await dashboard();
});

test('"Send another email" confirms it, and shows the limit when it is reached', async () => {
  statusIs(false);
  server.on('POST /auth/email-verification', { status: 202 });
  const user = openAppAt('/dashboard', maya());
  await user.click(await screen.findByRole('button', { name: 'Send another email' }));
  await screen.findByText('Email sent. It can take a minute to arrive.');

  const limit = "We've sent 3 emails in the last hour. Check your spam folder, or try again later.";
  server.on('POST /auth/email-verification', fails(429, limit));
  await user.click(screen.getByRole('button', { name: 'Send another email' }));
  await screen.findByText(limit);
});

test('"Send another email" opens the dashboard when the email is already verified', async () => {
  server.on('GET /auth/email-verification', neverReplies);
  server.on('POST /auth/email-verification', fails(409, 'Your email is already verified.'));
  studentDashboardLoads();
  const user = openAppAt('/dashboard', maya());

  await user.click(await screen.findByRole('button', { name: 'Send another email' }));

  await dashboard();
});

test('a wrong address leads back to sign-up, logged out', async () => {
  statusIs(false);
  const user = openAppAt('/dashboard', maya());

  await user.click(await screen.findByRole('button', { name: 'Wrong address? Log out and sign up again' }));

  await screen.findByRole('heading', { name: 'Create your account' });
  expect(readLogin()).toBeNull();
});

test('the waiting page has a way to log out', async () => {
  statusIs(false);
  const user = openAppAt('/dashboard', maya());

  await user.click(await screen.findByRole('button', { name: 'Log out' }));

  await screen.findByRole('heading', { name: 'Welcome back' });
  expect(readLogin()).toBeNull();
});

test('a check-in code scanned before signing up is still there after verifying', async () => {
  statusIs(false);
  studentDashboardLoads();
  const user = openAppAt('/check-in/K7MQ2XPA', maya());
  await waitingPage();

  statusIs(true);
  await user.click(screen.getByRole('button', { name: "I've verified" }));

  await dashboard();
  expect(((await screen.findByLabelText(/check-in code/i)) as HTMLInputElement).value).toBe('K7MQ2XPA');
});

const linkGives = (result: 'VERIFIED' | 'ALREADY_VERIFIED') => server.on('POST /auth/verify-email', ok({ result }));
const REFUSED = 'This link has expired or was already used.';
const OTHER_ACCOUNT =
  'This link is for a different account. Log out, then log in with the address the email was sent to.';

test('opening the link verifies at once, and the dashboard says so only until it is reloaded', async () => {
  linkGives('VERIFIED');
  studentDashboardLoads();
  openAppAt('/verify-email#token=abc123', maya(), { strict: true });

  await screen.findByText('Your email is verified');
  await dashboard();
  expect(window.location.href).not.toContain('abc123');
  expect(server.requests('POST /auth/verify-email').map((request) => request.body)).toEqual([{ token: 'abc123' }]);
  expect(readLogin()?.emailVerified).toBe(true);

  cleanup();
  openAppAt('/dashboard');
  await dashboard();
  expect(screen.queryByText('Your email is verified')).toBeNull();
});

test('the token leaves the address bar before the server answers', async () => {
  server.on('POST /auth/verify-email', neverReplies);
  openAppAt('/verify-email#token=abc123', maya());

  await screen.findByText('Verifying your email...');
  expect(window.location.hash).toBe('');
});

test('clicking an old link once verified says it is already verified', async () => {
  linkGives('ALREADY_VERIFIED');
  studentDashboardLoads();
  openAppAt('/verify-email#token=abc123', loginAs('STUDENT'));

  await screen.findByText('Your email is already verified');
  await dashboard();
});

test('a link opened while logged out is finished by logging in', async () => {
  linkGives('VERIFIED');
  studentDashboardLoads();
  server.on('POST /auth/login', ok(maya()));
  const user = openAppAt('/verify-email#token=abc123');

  await screen.findByText('Log in to finish verifying your email.');
  expect(requested('POST /auth/verify-email')).toBe(0);
  await user.type(screen.getByLabelText('Email address'), 'maya@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-test-password');
  await user.click(screen.getByRole('button', { name: 'Sign in' }));

  await screen.findByText('Your email is verified');
  expect(server.requests('POST /auth/verify-email').map((request) => request.body)).toEqual([{ token: 'abc123' }]);
});

test('a link for a different account says so, is forgotten, and offers to log out', async () => {
  server.on('POST /auth/verify-email', fails(409, OTHER_ACCOUNT));
  const user = openAppAt('/verify-email#token=anas-link', loginAs('STUDENT', { email: 'leo@college.edu' }));

  await screen.findByText(OTHER_ACCOUNT);
  expect(pendingVerification()).toBeNull();
  await user.click(screen.getByRole('button', { name: 'Log out' }));

  await screen.findByRole('heading', { name: 'Welcome back' });
  expect(screen.queryByText('Log in to finish verifying your email.')).toBeNull();
  expect(readLogin()).toBeNull();
});

test('a link for a different account does not keep its reader from their own dashboard', async () => {
  server.on('POST /auth/verify-email', fails(409, OTHER_ACCOUNT));
  studentDashboardLoads();
  const user = openAppAt('/verify-email#token=anas-link', loginAs('STUDENT', { email: 'leo@college.edu' }));

  await user.click(await screen.findByRole('link', { name: 'Go to your dashboard' }));

  await dashboard();
});

test('a refused link offers a new one, and does not come back', async () => {
  server.on('POST /auth/verify-email', fails(400, REFUSED));
  server.on('POST /auth/email-verification', { status: 202 });
  statusIs(false);
  const user = openAppAt('/verify-email#token=used-up', maya());

  await screen.findByText(REFUSED);
  await user.click(screen.getByRole('button', { name: 'Send a new link' }));
  await screen.findByText('Email sent. It can take a minute to arrive.');

  await user.click(screen.getByRole('link', { name: 'Go to your dashboard' }));
  await waitingPage();
});

test('a link with no token is refused without asking the server', async () => {
  openAppAt('/verify-email', maya());

  await screen.findByText(REFUSED);
  screen.getByRole('button', { name: 'Send a new link' });
  expect(requested('POST /auth/verify-email')).toBe(0);
});

test('if the server cannot be reached, "Try again" sends the same link', async () => {
  server.on('POST /auth/verify-email', fails(503));
  studentDashboardLoads();
  const user = openAppAt('/verify-email#token=abc123', maya());
  await user.click(await screen.findByRole('button', { name: 'Try again' }));
  await waitFor(() => expect(requested('POST /auth/verify-email')).toBe(2));

  linkGives('VERIFIED');
  await user.click(await screen.findByRole('button', { name: 'Try again' }));

  await screen.findByText('Your email is verified');
  expect(server.requests('POST /auth/verify-email').map((request) => request.body)).toEqual(
    Array(3).fill({ token: 'abc123' })
  );
});

test('a login that has ended keeps the link for after logging in again', async () => {
  server.on('POST /auth/verify-email', fails(401));
  openAppAt('/verify-email#token=abc123', maya());

  await screen.findByText('Log in to finish verifying your email.');
  expect(screen.queryByText('Your session expired. Please sign in again.')).toBeNull();
});

test('logging out forgets a link that is still waiting', async () => {
  server.on('POST /auth/verify-email', fails(401));
  server.on('POST /auth/reset-password', { status: 204 });
  openAppAt('/verify-email#token=abc123', maya());
  await screen.findByText('Log in to finish verifying your email.');
  expect(pendingVerification()).toBe('abc123');
  cleanup();

  const user = openAppAt('/reset-password#token=reset');
  await user.type(await screen.findByLabelText('New password'), 'a-new-password');
  await user.type(screen.getByLabelText('Confirm new password'), 'a-new-password');
  await user.click(screen.getByRole('button', { name: 'Set new password' }));

  await screen.findByText('Password changed, please log in.');
  expect(pendingVerification()).toBeNull();
});

test('"Send a new link" on a refused link opens the dashboard when the email is already verified', async () => {
  server.on('POST /auth/verify-email', fails(400, REFUSED));
  server.on('POST /auth/email-verification', fails(409, 'Your email is already verified.'));
  studentDashboardLoads();
  const user = openAppAt('/verify-email#token=used-up', maya());

  await user.click(await screen.findByRole('button', { name: 'Send a new link' }));

  await dashboard();
});

test('while verifying keeps failing, there is still a way to the dashboard', async () => {
  server.on('POST /auth/verify-email', fails(503));
  studentDashboardLoads();
  const user = openAppAt('/verify-email#token=abc123', loginAs('STUDENT'));

  await user.click(await screen.findByRole('link', { name: 'Go to your dashboard' }));

  await dashboard();
});

test('a new link pasted into the same tab is used, and leaves the address bar', async () => {
  server.on('POST /auth/verify-email', fails(400, REFUSED));
  studentDashboardLoads();
  openAppAt('/verify-email#token=old', maya());
  await screen.findByText(REFUSED);

  const paste = (token: string) =>
    act(() => {
      window.location.hash = `#token=${token}`;
    });
  paste('also-old');
  await waitFor(() => expect(requested('POST /auth/verify-email')).toBe(2));
  expect(window.location.href).not.toContain('token');

  linkGives('VERIFIED');
  paste('new');
  await screen.findByText('Your email is verified');
  expect(server.requests('POST /auth/verify-email').map((request) => request.body)).toEqual([
    { token: 'old' },
    { token: 'also-old' },
    { token: 'new' }
  ]);
});

test('a reply that arrives after someone else logs in does not mark them verified', async () => {
  let answer: (reply: ReturnType<typeof fails>) => void = () => {};
  statusIs(false);
  server.on('POST /auth/email-verification', () => new Promise((resolve) => { answer = resolve; }));
  server.on('POST /auth/login', ok(loginAs('STUDENT', { userId: 2, email: 'leo@college.edu', emailVerified: false })));
  const user = openAppAt('/dashboard', maya());
  await user.click(await screen.findByRole('button', { name: 'Send another email' }));
  await user.click(screen.getByRole('button', { name: 'Log out' }));
  await user.type(await screen.findByLabelText('Email address'), 'leo@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-test-password');
  await user.click(screen.getByRole('button', { name: 'Sign in' }));
  await screen.findByText('leo@college.edu');

  await act(async () => answer(fails(409, 'Your email is already verified.')));

  await waitingPage();
  expect(readLogin()?.emailVerified).toBe(false);
});
