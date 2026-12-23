import axios, { isAxiosError, type Method } from 'axios';
import type { z } from 'zod';
import { report } from '../errorReports/errorReports.ts';
import { clearLogin, readLogin, shouldSignOut } from './session.ts';

const http = axios.create({ baseURL: '/api' });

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
  signedIn?: boolean;
}

const send = async ({ method, url, data, params, signedIn = true }: Request): Promise<unknown> => {
  const login = signedIn ? readLogin() : null;
  try {
    const response = await http.request({
      method,
      url,
      data,
      params,
      headers: login ? { Authorization: `Bearer ${login.token}` } : undefined
    });
    return response.data;
  } catch (error) {
    const current = readLogin();
    const loginReplaced = current !== null && current.token !== login?.token;
    if (isAxiosError(error) && shouldSignOut({ status: error.response?.status, needsLogin: signedIn, loginReplaced })) {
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
  get: <T>(url: string, schema: z.ZodType<T>, options: { params?: object; signedIn?: boolean } = {}) =>
    read(schema, { method: 'GET', url, ...options }),
  post: <T>(url: string, data: unknown, schema: z.ZodType<T>, options: { signedIn?: boolean } = {}) =>
    read(schema, { method: 'POST', url, data, ...options }),
  postWithoutReply: async (url: string, data: unknown, options: { signedIn?: boolean } = {}): Promise<void> => {
    await send({ method: 'POST', url, data, ...options });
  },
  put: <T>(url: string, data: unknown, schema: z.ZodType<T>) => read(schema, { method: 'PUT', url, data }),
  delete: async (url: string): Promise<void> => {
    await send({ method: 'DELETE', url });
  }
};
