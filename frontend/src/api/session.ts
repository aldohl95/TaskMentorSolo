import { AuthResponseSchema, type AuthResponse } from './schemas.ts';

const STORAGE_KEY = 'user';

interface Refusal {
  status: number | undefined;
  needsLogin: boolean;
  loginReplaced: boolean;
}

export const shouldSignOut = ({ status, needsLogin, loginReplaced }: Refusal) =>
  needsLogin && !loginReplaced && status === 401;

const isTokenExpired = (token: string) => {
  try {
    const encoded = token.split('.')[1];
    if (encoded === undefined) return true;
    const payload: unknown = JSON.parse(atob(encoded.replace(/-/g, '+').replace(/_/g, '/')));
    if (typeof payload !== 'object' || payload === null) return true;
    return 'exp' in payload && typeof payload.exp === 'number' && payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
};

export const saveLogin = (login: AuthResponse) => {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(login));
};

export const clearLogin = () => {
  localStorage.removeItem(STORAGE_KEY);
};

export const readLogin = (): AuthResponse | null => {
  try {
    const parsed = AuthResponseSchema.safeParse(JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null'));
    if (!parsed.success || isTokenExpired(parsed.data.token)) {
      clearLogin();
      return null;
    }
    return parsed.data;
  } catch {
    clearLogin();
    return null;
  }
};

export const onLoginChangedInAnotherTab = (handler: (login: AuthResponse | null) => void) => {
  const listener = ({ key }: StorageEvent) => {
    if (key === STORAGE_KEY || key === null) handler(readLogin());
  };
  window.addEventListener('storage', listener);
  return () => window.removeEventListener('storage', listener);
};
