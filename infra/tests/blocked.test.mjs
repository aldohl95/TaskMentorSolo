import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import getErrorMessage from '../../frontend/src/utils/errorMessage.ts';

test('the app shows the message sent to a network that is over the limit', () => {
  const data = JSON.parse(readFileSync(new URL('../blocked.json', import.meta.url), 'utf8'));
  assert.equal(getErrorMessage({ response: { data } }), 'Too many requests from your network. Wait 5 minutes and try again.');
});
