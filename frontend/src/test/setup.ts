import { cleanup, configure } from '@testing-library/react';
import { afterEach, beforeEach, vi } from 'vitest';
import { fails, ok, server } from './fakeServer.ts';

server.install();

const HIDDEN_PAGE = '[style*="display: none"]';
configure({ defaultIgnore: `script, style, ${HIDDEN_PAGE}, ${HIDDEN_PAGE} *` });

window.matchMedia = (media) =>
  Object.assign(new EventTarget(), { media, matches: false, onchange: null, addListener: () => {}, removeListener: () => {} });

HTMLDialogElement.prototype.showModal = function () {
  this.open = true;
};
HTMLDialogElement.prototype.close = function () {
  this.open = false;
};

beforeEach(() => {
  server.on('POST /auth/logout', { status: 204 });
  server.on('GET /subjects/tutored', ok([]));
  server.on('GET /mentors/2/drop-ins', ok({ dropIns: [], more: false }));
  server.on('GET /mentors/profile', fails(404));
  server.on('GET /availability/hours', ok([]));
  server.on('GET /attendance/mine', ok([]));
  server.on('GET /availability/slots', ok([]));
  server.on('GET /bookings/mentor', ok([]));
  server.on('GET /mentors/courses', ok([]));
  server.on('GET /subjects', ok([]));
  server.on('GET /admin/mentors', ok([]));
  server.on('GET /admin/courses', ok([]));
  server.on('GET /admin/subjects', ok([]));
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
