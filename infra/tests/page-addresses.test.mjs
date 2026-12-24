import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import vm from 'node:vm';

const context = vm.createContext({});
vm.runInContext(readFileSync(new URL('../page-addresses.js', import.meta.url), 'utf8'), context);

const visit = (uri, host = 'taskmentorhub.com') =>
  JSON.parse(JSON.stringify(context.handler({ request: { uri, headers: { host: { value: host } }, querystring: {} } })));

test('page addresses open the app when loaded directly', () => {
  for (const uri of ['/', '/home', '/mentor/today', '/check-in/AB12', '/verify-email']) {
    assert.equal(visit(uri).uri, '/index.html', uri);
  }
});

test('files are left alone, so a missing script is an error and not a page', () => {
  for (const uri of ['/assets/index-a1b2.js', '/favicon.svg', '/index.html']) {
    assert.equal(visit(uri).uri, uri);
  }
});

test('www goes to the main address and keeps the page', () => {
  const reply = visit('/check-in/AB12', 'www.taskmentorhub.com');
  assert.equal(reply.statusCode, 301);
  assert.equal(reply.headers.location.value, 'https://taskmentorhub.com/check-in/AB12');
});
