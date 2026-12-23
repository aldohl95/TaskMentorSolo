import axios, { AxiosError, AxiosHeaders, type AxiosAdapter, type AxiosResponse } from 'axios';

export interface Reply {
  status: number;
  body?: unknown;
}

interface SentRequest {
  route: string;
  params: unknown;
  body: unknown;
  signedIn: boolean;
}

type Handler = Reply | ((request: SentRequest) => Reply | Promise<Reply>);

let handlers = new Map<string, Handler>();
let sent: SentRequest[] = [];

export const ok = (body?: unknown): Reply => ({ status: 200, body });
export const fails = (status = 500, detail = 'Something broke'): Reply => ({ status, body: { status, detail } });
export const neverReplies = () => new Promise<Reply>(() => {});

const adapter: AxiosAdapter = async (config) => {
  const request: SentRequest = {
    route: `${config.method?.toUpperCase()} ${config.url}`,
    params: config.params,
    body: typeof config.data === 'string' ? JSON.parse(config.data) : undefined,
    signedIn: config.headers.has('Authorization')
  };
  sent.push(request);
  const handler = handlers.get(request.route);
  if (!handler) throw new Error(`The fake server has no reply for ${request.route}`);
  const { status, body } = typeof handler === 'function' ? await handler(request) : handler;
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
