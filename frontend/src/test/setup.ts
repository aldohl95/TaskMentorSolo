import { cleanup } from '@testing-library/react';
import { afterEach, beforeEach, vi } from 'vitest';
import { ok, server } from './fakeServer.ts';

server.install();

beforeEach(() => server.on('GET /subjects/tutored', ok([])));

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  server.reset();
  localStorage.clear();
  vi.restoreAllMocks();
  window.history.replaceState(null, '', '/');
});
