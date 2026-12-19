import { test } from 'node:test';
import assert from 'node:assert/strict';
import { shouldSignOut } from './session.ts';

test('a rejected login signs the user out', () => {
  assert.equal(shouldSignOut({ status: 401, needsLogin: true, loginReplaced: false }), true);
});

test('a wrong password on the sign-in page does not count as an expired session', () => {
  assert.equal(shouldSignOut({ status: 401, needsLogin: false, loginReplaced: false }), false);
});

test('being refused an action keeps the user signed in', () => {
  assert.equal(shouldSignOut({ status: 403, needsLogin: true, loginReplaced: false }), false);
});

test('other failures and successes keep the user signed in', () => {
  for (const status of [200, 400, 404, 409, 500, undefined]) {
    assert.equal(shouldSignOut({ status, needsLogin: true, loginReplaced: false }), false, `status ${status}`);
  }
});
