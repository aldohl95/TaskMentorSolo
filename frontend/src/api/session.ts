import { AuthResponseSchema, type AuthResponse } from './schemas.ts';

const STORAGE_KEY = 'user';

interface Refusal {
  status: number | undefined;
  needsLogin: boolean;
  loginReplaced: boolean;
}

export const shouldSignOut = ({ status, needsLogin, loginReplaced }: Refusal) =>
  needsLogin && !loginReplaced && status === 401;

export const isSameLogin = (one: AuthResponse | null, other: AuthResponse | null) =>
  one?.userId === other?.userId && one?.expiresAt === other?.expiresAt;

export const saveLogin = (login: AuthResponse) => {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(login));
};

export const clearLogin = () => {
  localStorage.removeItem(STORAGE_KEY);
};

export const readLogin = (): AuthResponse | null => {
  try {
    const parsed = AuthResponseSchema.safeParse(JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null'));
    if (!parsed.success || Date.parse(parsed.data.expiresAt) <= Date.now()) {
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
