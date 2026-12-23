import { screen } from '@testing-library/react';
import { expect, test } from 'vitest';
import { openAppAt } from '../test/app.tsx';
import { server } from '../test/fakeServer.ts';

test('sign-up refuses mismatched or short passwords before asking the server', async () => {
  const user = openAppAt('/register');
  await user.type(await screen.findByLabelText('Email address'), 'maya@college.edu');
  await user.type(screen.getByLabelText('Password'), 'a-new-password');
  await user.type(screen.getByLabelText('Confirm Password'), 'a-different-one');
  await user.click(screen.getByRole('button', { name: 'Register' }));
  await screen.findByText('Passwords do not match');

  await user.clear(screen.getByLabelText('Password'));
  await user.type(screen.getByLabelText('Password'), 'short');
  await user.clear(screen.getByLabelText('Confirm Password'));
  await user.type(screen.getByLabelText('Confirm Password'), 'short');
  await user.click(screen.getByRole('button', { name: 'Register' }));

  await screen.findByText('Password must be at least 6 characters');
  expect(server.requests('POST /auth/register')).toEqual([]);
});
