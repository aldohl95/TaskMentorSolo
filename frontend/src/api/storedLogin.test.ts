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

const { isSameLogin, readLogin } = await import('./session.ts');

const inSeconds = (seconds: number) => new Date(Date.now() + seconds * 1000).toISOString();
const valid = {
  email: 'a@b.edu',
  role: 'STUDENT',
  roles: ['STUDENT'],
  userId: 7,
  emailVerified: true,
  expiresAt: inSeconds(3600)
};

const readBack = (saved: unknown) => {
  localStorage.setItem('user', typeof saved === 'string' ? saved : JSON.stringify(saved));
  return readLogin();
};

const assertDropped = (saved: unknown) => {
  assert.equal(readBack(saved), null);
  assert.equal(localStorage.getItem('user'), null);
};

beforeEach(() => store.clear());

test('returns the stored user until the login runs out', () => {
  assert.deepEqual(readBack(valid), valid);
});

// Regression: an expired token used to look "logged in" until an API call failed.
test('clears and ignores a login that has run out', () => {
  assertDropped({ ...valid, expiresAt: inSeconds(-60) });
});

test('clears corrupt storage instead of throwing', () => {
  assertDropped('{not json');
});

test('treats a login whose expiry time cannot be read as logged out', () => {
  assertDropped({ ...valid, expiresAt: 'not-a-time' });
});

test('treats a stored user without the fields the app needs as logged out', () => {
  assertDropped({ ...valid, role: 'OWNER' });
});

test('drops a login stored before emails were verified, so its owner signs in again', () => {
  assertDropped({ ...valid, emailVerified: undefined });
});

test('drops a login stored with its token, so the token does not stay in the browser', () => {
  assertDropped({ ...valid, expiresAt: undefined, token: 'header.payload.signature' });
});

test('returns null when nobody is logged in', () => {
  assert.equal(readLogin(), null);
});

test('a login is the same one after its details change, but not after logging in again or as someone else', () => {
  const login = readBack(valid);
  assert.equal(isSameLogin(login, readBack({ ...valid, emailVerified: false, roles: ['STUDENT', 'MENTOR'] })), true);
  assert.equal(isSameLogin(login, readBack({ ...valid, expiresAt: inSeconds(7200) })), false);
  assert.equal(isSameLogin(login, readBack({ ...valid, userId: 8 })), false);
  assert.equal(isSameLogin(login, null), false);
});
