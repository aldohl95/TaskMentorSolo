import { screen, waitFor, within } from '@testing-library/react';
import { expect, test } from 'vitest';
import { openAppAt } from '../test/app.tsx';
import { loginAs } from '../test/data.ts';
import { fails, ok, server } from '../test/fakeServer.ts';

const kim = { allowedEmailId: 3, email: 'kim@elsewhere.org', addedAt: '2027-01-04T09:00:00-08:00', signedUp: false };
const lou = { allowedEmailId: 2, email: 'lou@elsewhere.org', addedAt: '2027-01-02T09:00:00-08:00', signedUp: true };

const section = async () => within(await screen.findByRole('region', { name: 'Let someone else join' }));

test('an admin adds an address and sees who has signed up', async () => {
  server.on('GET /admin/allowed-emails', ok([lou]));
  server.on('POST /admin/allowed-emails', () => {
    server.on('GET /admin/allowed-emails', ok([kim, lou]));
    return ok(kim);
  });
  const user = openAppAt('/admin/students', loginAs('ADMIN'));
  await user.type((await section()).getByLabelText('Email address to add'), 'kim@elsewhere.org');
  await user.click((await section()).getByRole('button', { name: 'Add' }));

  await screen.findByText('kim@elsewhere.org can sign up now. Tell them, because we don’t email them.');
  await waitFor(async () => expect((await section()).getAllByRole('listitem').map((row) => row.textContent)).toEqual([
    'kim@elsewhere.orgAdded Monday, Jan 4, 2027. Not signed up yet.Remove',
    'lou@elsewhere.orgAdded Saturday, Jan 2, 2027. Signed up.Remove'
  ]));
  expect(server.requests('POST /admin/allowed-emails')[0]?.body).toEqual({ email: 'kim@elsewhere.org' });
});

test('removing an address says whether their account keeps working', async () => {
  server.on('GET /admin/allowed-emails', ok([kim, lou]));
  server.on('DELETE /admin/allowed-emails/3', { status: 204 });
  server.on('DELETE /admin/allowed-emails/2', { status: 204 });
  const user = openAppAt('/admin/students', loginAs('ADMIN'));

  await user.click(await (await section()).findByRole('button', { name: 'Remove kim@elsewhere.org' }));
  await screen.findByText('kim@elsewhere.org can no longer sign up.');

  await user.click(await (await section()).findByRole('button', { name: 'Remove lou@elsewhere.org' }));
  await screen.findByText('lou@elsewhere.org is off the list. Their account still works.');
});

test('an address the server refuses stays in the box', async () => {
  server.on('GET /admin/allowed-emails', ok([]));
  server.on('POST /admin/allowed-emails', fails(500, 'An unexpected error occurred. Please try again later.'));
  const user = openAppAt('/admin/students', loginAs('ADMIN'));
  const box = (await section()).getByLabelText('Email address to add');
  await user.type(box, 'kim@elsewhere.org');
  await user.click((await section()).getByRole('button', { name: 'Add' }));

  await screen.findByText('An unexpected error occurred. Please try again later.');
  expect(box).toHaveProperty('value', 'kim@elsewhere.org');
});
