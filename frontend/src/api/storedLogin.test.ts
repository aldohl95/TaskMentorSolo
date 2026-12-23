import { test, beforeEach } from 'node:test';
import assert from 'node:assert/strict';

// Minimal in-memory localStorage so the service can run under Node.
const store = new Map<string, string>();
const fakeStorage: Storage = {
  get length() {
    return store.size;
  },
  clear: () => store.clear(),
  key: (index: number) => [...store.keys()][index] ?? null,
  getItem: (k: string) => store.get(k) ?? null,
  setItem: (k: string, v: string) => {
    store.set(k, String(v));
  },
  removeItem: (k: string) => {
    store.delete(k);
  },
};
globalThis.localStorage = fakeStorage;

const { readLogin } = await import('./session.ts');

const b64url = (obj: object) =>
  btoa(JSON.stringify(obj)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
const fakeToken = (exp: number) => `${b64url({ alg: 'HS256' })}.${b64url({ sub: 'a@b.edu', exp })}.signature`;
const nowSeconds = () => Math.floor(Date.now() / 1000);

beforeEach(() => store.clear());

test('returns the stored user while the token is valid', () => {
  const user = { token: fakeToken(nowSeconds() + 3600), email: 'a@b.edu', role: 'STUDENT', roles: ['STUDENT'], userId: 7, emailVerified: true };
  localStorage.setItem('user', JSON.stringify(user));
  assert.deepEqual(readLogin(), user);
});

// Regression: an expired token used to look "logged in" until an API call failed.
test('clears and ignores an expired token', () => {
  localStorage.setItem('user', JSON.stringify({ token: fakeToken(nowSeconds() - 60) }));
  assert.equal(readLogin(), null);
  assert.equal(localStorage.getItem('user'), null);
});

test('clears corrupt storage instead of throwing', () => {
  localStorage.setItem('user', '{not json');
  assert.equal(readLogin(), null);
  assert.equal(localStorage.getItem('user'), null);
});

test('treats a malformed token as logged out', () => {
  localStorage.setItem('user', JSON.stringify({ token: 'not-a-jwt' }));
  assert.equal(readLogin(), null);
});

test('treats a stored user without the fields the app needs as logged out', () => {
  localStorage.setItem('user', JSON.stringify({ token: fakeToken(nowSeconds() + 3600), email: 'a@b.edu', role: 'OWNER' }));
  assert.equal(readLogin(), null);
  assert.equal(localStorage.getItem('user'), null);
});

test('drops a login stored before emails were verified, so its owner signs in again', () => {
  const old = { token: fakeToken(nowSeconds() + 3600), email: 'a@b.edu', role: 'STUDENT', roles: ['STUDENT'], userId: 7 };
  localStorage.setItem('user', JSON.stringify(old));
  assert.equal(readLogin(), null);
  assert.equal(localStorage.getItem('user'), null);
});

test('returns null when nobody is logged in', () => {
  assert.equal(readLogin(), null);
});
