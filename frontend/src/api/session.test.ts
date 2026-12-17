import { test } from 'node:test';
import assert from 'node:assert/strict';
import { shouldSignOut } from './session.ts';

test('a rejected login signs the user out', () => {
  assert.equal(shouldSignOut({ status: 401, sentLogin: true }), true);
});

test('a wrong password on the sign-in page does not count as an expired session', () => {
  assert.equal(shouldSignOut({ status: 401, sentLogin: false }), false);
});

test('being refused an action keeps the user signed in', () => {
  assert.equal(shouldSignOut({ status: 403, sentLogin: true }), false);
});

test('other failures and successes keep the user signed in', () => {
  for (const status of [200, 400, 404, 409, 500, undefined]) {
    assert.equal(shouldSignOut({ status, sentLogin: true }), false, `status ${status}`);
  }
});
