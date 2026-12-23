import { readLogin } from '../api/session.ts';
import { buildReport, REPORTS_URL, type ErrorReport, type Where } from './buildReport.ts';

type Send = (url: string, report: ErrorReport, options: { signedIn: boolean }) => Promise<void>;

const MOST_PER_PAGE_LOAD = 10;

let send: Send | null = null;
let sent = new Set<string>();
let seen = new WeakSet<object>();

export const report = (error: unknown, where: Where) => {
  if (!send) return;
  try {
    if (typeof error === 'object' && error !== null) {
      if (seen.has(error)) return;
      seen.add(error);
    }
    const built = buildReport(error, where, {
      origin: window.location.origin,
      pathname: window.location.pathname,
      userAgent: navigator.userAgent,
      role: readLogin()?.role ?? 'SIGNED_OUT',
      version: import.meta.env.VITE_APP_VERSION
    });
    if (!built) return;
    const problem = JSON.stringify(built);
    if (sent.has(problem) || sent.size >= MOST_PER_PAGE_LOAD) return;
    sent.add(problem);
    send(REPORTS_URL, built, { signedIn: false }).catch(() => {});
  } catch {
    return;
  }
};

export const startErrorReports = (sender: Send) => {
  const onError = ({ error }: ErrorEvent) => report(error, { kind: 'uncaught' });
  const onRejection = ({ reason }: PromiseRejectionEvent) => report(reason, { kind: 'uncaught' });
  window.addEventListener('error', onError);
  window.addEventListener('unhandledrejection', onRejection);
  send = sender;
  return () => {
    window.removeEventListener('error', onError);
    window.removeEventListener('unhandledrejection', onRejection);
    send = null;
    sent = new Set();
    seen = new WeakSet();
  };
};
