import { cleanup } from '@testing-library/react';
import { afterEach, beforeEach, vi } from 'vitest';
import { fails, ok, server } from './fakeServer.ts';

server.install();

beforeEach(() => {
  server.on('POST /auth/logout', { status: 204 });
  server.on('GET /subjects/tutored', ok([]));
  server.on('GET /mentors/profile', fails(404));
  server.on('GET /availability/hours', ok([]));
  server.on('GET /attendance/mine', ok([]));
  server.on('GET /admin/attendance', ok({ rows: [], sessions: [] }));
  server.on('GET /reports/hours', ok({ rows: [], studentMinutes: 0, tutorMinutes: 0 }));
  server.on('GET /admin/reports/hours', ok({ rows: [], studentMinutes: 0, tutorMinutes: 0 }));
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
