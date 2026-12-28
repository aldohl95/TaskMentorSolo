import { screen } from '@testing-library/react';
import { expect, test } from 'vitest';
import { openAppAt, openAppAsStudent } from '../test/app.tsx';
import { fails, ok, server } from '../test/fakeServer.ts';

test('anyone can open help and privacy from the sign-in and sign-up pages, without an account', async () => {
  server.on('GET /help', ok({ supportEmail: 'help@college.edu' }));
  const user = openAppAt('/register');
  await screen.findByText(/^By creating an account, you agree to the rules/);
  await user.click(await screen.findByRole('link', { name: 'Help and privacy' }));

  await screen.findByRole('heading', { name: 'Help and privacy' });
  expect((await screen.findAllByRole('link', { name: 'help@college.edu' }))[0]?.getAttribute('href')).toBe('mailto:help@college.edu');
  await user.click(screen.getByRole('link', { name: 'Back to TaskMentor' }));
  await user.click(await screen.findByRole('link', { name: 'Help and privacy' }));
  await screen.findByRole('heading', { name: 'Tester privacy notice' });
});

test('someone logged in finds it on every page, and goes back to their own', async () => {
  server.on('GET /help', ok({ supportEmail: 'help@college.edu' }));
  server.on('GET /students/profile', fails(404));
  server.on('GET /bookings/student', ok([]));
  const user = openAppAsStudent('/bookings');
  await user.click(await screen.findByRole('link', { name: 'Help and privacy' }));
  await user.click(await screen.findByRole('link', { name: 'Back to TaskMentor' }));

  await screen.findByRole('navigation', { name: 'Main' });
});

test('when the support address does not load, the rules and privacy still show, and it can be tried again', async () => {
  server.on('GET /help', fails());
  const user = openAppAt('/help');
  await screen.findByRole('heading', { name: 'Rules' });
  const retry = await screen.findByRole('button', { name: 'Try again' });

  server.on('GET /help', ok({ supportEmail: 'help@college.edu' }));
  await user.click(retry);
  await screen.findAllByRole('link', { name: 'help@college.edu' });
});
