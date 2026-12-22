import { cleanup } from '@testing-library/react';
import { afterEach, beforeEach, vi } from 'vitest';
import { fails, ok, server } from './fakeServer.ts';

server.install();

beforeEach(() => {
  server.on('GET /subjects/tutored', ok([]));
  server.on('GET /mentors/profile', fails(404));
});

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  server.reset();
  localStorage.clear();
  sessionStorage.clear();
  vi.restoreAllMocks();
  window.history.replaceState(null, '', '/');
});
