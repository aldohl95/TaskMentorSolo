import { test } from 'node:test';
import assert from 'node:assert/strict';
import newPasswordProblem from './newPassword.ts';

test('two different passwords do not match, whatever their length', () => {
  assert.equal(newPasswordProblem('a-new-password', 'a-different-one'), 'Passwords do not match');
  assert.equal(newPasswordProblem('short', 'shorT'), 'Passwords do not match');
});

test('a matching password needs at least 12 characters', () => {
  assert.equal(newPasswordProblem('elevenchars', 'elevenchars'), 'Password must be at least 12 characters');
  assert.equal(newPasswordProblem('twelve chars', 'twelve chars'), null);
});
