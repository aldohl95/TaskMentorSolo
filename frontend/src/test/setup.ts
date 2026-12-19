import { cleanup } from '@testing-library/react';
import { afterEach, vi } from 'vitest';
import { server } from './fakeServer.ts';

server.install();

afterEach(() => {
  cleanup();
  vi.useRealTimers();
  server.reset();
  localStorage.clear();
  vi.restoreAllMocks();
  window.history.replaceState(null, '', '/');
});
