import axios, { isAxiosError, type Method } from 'axios';
import type { z } from 'zod';
import { report } from '../errorReports/errorReports.ts';
import { clearLogin, isSameLogin, readLogin, shouldSignOut } from './session.ts';

const BASE_URL = '/api';

const http = axios.create({ baseURL: BASE_URL });

let sessionExpired: () => void = () => {};

export const onSessionExpired = (handler: () => void) => {
  sessionExpired = handler;
  return () => {
    sessionExpired = () => {};
  };
};

interface Request {
  method: Method;
  url: string;
  data?: unknown;
  params?: object;
  needsLogin?: boolean;
}

const send = async ({ method, url, data, params, needsLogin = true }: Request): Promise<unknown> => {
  const login = needsLogin ? readLogin() : null;
  try {
    const response = await http.request({ method, url, data, params });
    return response.data;
  } catch (error) {
    const current = readLogin();
    const loginReplaced = current !== null && !isSameLogin(current, login);
    if (isAxiosError(error) && shouldSignOut({ status: error.response?.status, needsLogin, loginReplaced })) {
      clearLogin();
      sessionExpired();
    }
    report(error, { kind: 'request', method, url });
    throw error;
  }
};

const read = async <T>(schema: z.ZodType<T>, request: Request): Promise<T> => {
  const reply = await send(request);
  try {
    return schema.parse(reply);
  } catch (error) {
    report(error, { kind: 'request', method: request.method, url: request.url });
    throw error;
  }
};

export const api = {
  get: <T>(url: string, schema: z.ZodType<T>, options: { params?: object; needsLogin?: boolean } = {}) =>
    read(schema, { method: 'GET', url, ...options }),
  post: <T>(url: string, data: unknown, schema: z.ZodType<T>, options: { needsLogin?: boolean } = {}) =>
    read(schema, { method: 'POST', url, data, ...options }),
  postWithoutReply: async (url: string, data: unknown, options: { needsLogin?: boolean } = {}): Promise<void> => {
    await send({ method: 'POST', url, data, ...options });
  },
  postWithoutCookies: async (url: string, data: unknown): Promise<void> => {
    await fetch(`${BASE_URL}${url}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(data),
      credentials: 'omit'
    });
  },
  put: <T>(url: string, data: unknown, schema: z.ZodType<T>) => read(schema, { method: 'PUT', url, data }),
  delete: async (url: string): Promise<void> => {
    await send({ method: 'DELETE', url });
  }
};
