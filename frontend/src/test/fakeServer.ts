import axios, { AxiosError, AxiosHeaders, type AxiosAdapter, type AxiosResponse } from 'axios';

export interface Reply {
  status: number;
  body?: unknown;
}

interface SentRequest {
  route: string;
  params: unknown;
  body: unknown;
  cookies: boolean;
}

type Handler = Reply | ((request: SentRequest) => Reply | Promise<Reply>);

let handlers = new Map<string, Handler>();
let sent: SentRequest[] = [];

export const ok = (body?: unknown): Reply => ({ status: 200, body });
export const fails = (status = 500, detail = 'Something broke'): Reply => ({ status, body: { status, detail } });
export const neverReplies = () => new Promise<Reply>(() => {});

const answer = async (request: SentRequest): Promise<Reply> => {
  sent.push(request);
  const handler = handlers.get(request.route);
  if (!handler) throw new Error(`The fake server has no reply for ${request.route}`);
  return typeof handler === 'function' ? handler(request) : handler;
};

const parsed = (body: unknown): unknown => (typeof body === 'string' ? JSON.parse(body) : undefined);

const fakeFetch: typeof fetch = async (url, { method = 'GET', body, credentials } = {}) => {
  const { status, body: reply } = await answer({
    route: `${method} ${String(url).replace(/^\/api/, '')}`,
    params: undefined,
    body: parsed(body),
    cookies: credentials !== 'omit'
  });
  return new Response(reply === undefined ? null : JSON.stringify(reply), { status });
};

const adapter: AxiosAdapter = async (config) => {
  const { status, body } = await answer({
    route: `${config.method?.toUpperCase()} ${config.url}`,
    params: config.params,
    body: parsed(config.data),
    cookies: true
  });
  const response: AxiosResponse = {
    data: structuredClone(body),
    status,
    statusText: '',
    headers: new AxiosHeaders(),
    config
  };
  if (status >= 400) {
    throw new AxiosError(`Request failed with status ${status}`, AxiosError.ERR_BAD_RESPONSE, config, {}, response);
  }
  return response;
};

export const server = {
  install: () => {
    axios.defaults.adapter = adapter;
    globalThis.fetch = fakeFetch;
  },
  reset: () => {
    handlers = new Map();
    sent = [];
  },
  on: (route: string, handler: Handler) => {
    handlers.set(route, handler);
  },
  requests: (route: string) => sent.filter((request) => request.route === route)
};
