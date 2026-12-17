import test from 'node:test';
import assert from 'node:assert/strict';
import { PROFILE_STATUS, statusAfterLoadError } from './profileStatus.ts';

test('a 404 means a new user, so the empty form is ready to fill in', () => {
  assert.equal(statusAfterLoadError({ response: { status: 404 } }), PROFILE_STATUS.READY);
});

test('any other failure blocks the form so saving cannot erase a profile', () => {
  for (const error of [{ response: { status: 500 } }, { response: { status: 401 } }, { request: {} }, undefined]) {
    assert.equal(statusAfterLoadError(error), PROFILE_STATUS.FAILED);
  }
});
