import { isAxiosError } from 'axios';
import { ZodError } from 'zod';
import type { Role } from '../api/schemas.ts';

export type Where =
  | { kind: 'crash'; page?: string }
  | { kind: 'uncaught' }
  | { kind: 'request'; method: string; url: string };

export interface Page {
  origin: string;
  pathname: string;
  userAgent: string;
  role: Role | 'SIGNED_OUT';
  version: string;
}

export interface ErrorReport {
  kind: 'CRASH' | 'UNCAUGHT' | 'WRONG_REPLY' | 'SERVER_ERROR';
  errorType: string;
  place: string;
  status?: number;
  fields?: string[];
  positions?: string[];
  version: string;
  browser: string;
  role: Page['role'];
}

export const REPORTS_URL = '/error-reports';

const MOST_LISTED = 10;

const PAGES = [
  '/login', '/register', '/forgot-password', '/reset-password', '/verify-email', '/check-in', '/dashboard', '/help',
  '/home', '/find', '/bookings', '/profile',
  '/mentor/today', '/mentor/schedule', '/mentor/courses', '/mentor/hours', '/mentor/profile',
  '/admin/mentors', '/admin/courses', '/admin/hours', '/admin/reports', '/admin/students'
];

const BROWSERS: [name: string, version: RegExp][] = [
  ['Edge', /\bEdg(?:A|iOS)?\/(\d{1,4})/],
  ['Firefox', /\b(?:Firefox|FxiOS)\/(\d{1,4})/],
  ['Chrome', /\b(?:Chrome|CriOS)\/(\d{1,4})/],
  ['Safari', /\bVersion\/(\d{1,4}).*Safari\//]
];

const browserName = (userAgent: string) => {
  for (const [name, version] of BROWSERS) {
    const match = version.exec(userAgent);
    if (match) return `${name} ${match[1]}`;
  }
  return 'Other';
};

const errorType = (error: unknown) =>
  error instanceof Error && /^[A-Za-z0-9_]{1,60}$/.test(error.name) ? error.name : 'Error';

const positionIn = (line: string, ourFiles: string) => {
  const start = line.indexOf(ourFiles);
  if (start === -1 || !/^(\s*at .*|[^@]*@)?$/.test(line.slice(0, start))) return [];
  return /^([\w-]+\.js:\d+:\d+)\)?$/.exec(line.slice(start + ourFiles.length))?.[1] ?? [];
};

const withoutMessage = ({ message, stack = '' }: Error) => {
  const start = stack.indexOf(message);
  return /^\w+: $/.test(stack.slice(0, start)) ? stack.slice(start + message.length) : stack;
};

const positionsIn = (error: unknown, origin: string) => {
  if (!(error instanceof Error)) return [];
  return withoutMessage(error).split('\n').flatMap((line) => positionIn(line, `${origin}/assets/`)).slice(0, MOST_LISTED);
};

const pageName = (pathname: string) => {
  const [, first = '', second = ''] = pathname.split('/');
  return PAGES.find((page) => page === `/${first}/${second}` || page === `/${first}`) ?? '/';
};

const requestPattern = (method: string, url: string) =>
  `${method} ${url
    .split('/')
    .map((part) => (/^[A-Za-z_-]*(\.csv)?$/.test(part) ? part : ':id'))
    .join('/')}`;

const wrongFields = (error: ZodError) => {
  const paths = error.issues.map(({ path }) =>
    path.map((part) => (typeof part === 'string' && /^\w+$/.test(part) ? part : '[]')).join('/')
  );
  return [...new Set(paths)].filter((path) => path !== '' && path.length <= 100).slice(0, MOST_LISTED);
};

export const buildReport = (error: unknown, where: Where, page: Page): ErrorReport | null => {
  const common = {
    errorType: errorType(error),
    version: page.version,
    browser: browserName(page.userAgent),
    role: page.role
  };

  if (where.kind === 'request') {
    if (where.url === REPORTS_URL) return null;
    const place = requestPattern(where.method, where.url);
    if (error instanceof ZodError) return { ...common, kind: 'WRONG_REPLY', place, fields: wrongFields(error) };
    const status = isAxiosError(error) ? error.response?.status : undefined;
    return status !== undefined && status >= 500 ? { ...common, kind: 'SERVER_ERROR', place, status } : null;
  }

  const positions = positionsIn(error, page.origin);
  if (where.kind === 'crash') {
    const place = pageName(where.page ?? page.pathname);
    return { ...common, kind: 'CRASH', place, positions };
  }
  if (isAxiosError(error) || positions.length === 0) return null;
  return { ...common, kind: 'UNCAUGHT', place: pageName(page.pathname), positions };
};
