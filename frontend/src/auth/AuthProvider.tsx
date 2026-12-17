import { useCallback, useMemo, useState, type ReactNode } from 'react';
import authService from '../services/authService';
import { AuthContext } from './authContext';
import type { Credentials } from '../services/authService';
import type { Role } from '../types/api.ts';

export default function AuthProvider({ children }: { children: ReactNode }) {
  // Read storage synchronously so the very first render already knows who is
  // logged in. Reading it in a useEffect caused a redirect to /login on refresh.
  const [user, setUser] = useState(() => authService.getCurrentUser());

  const login = useCallback(async (credentials: Credentials) => {
    const loggedIn = await authService.login(credentials);
    setUser(loggedIn);
    return loggedIn;
  }, []);

  const register = useCallback(async (details: Credentials & { role: Role }) => {
    const registered = await authService.register(details);
    setUser(registered);
    return registered;
  }, []);

  const logout = useCallback(() => {
    authService.logout();
    setUser(null);
  }, []);

  const value = useMemo(() => ({ user, login, register, logout }), [user, login, register, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
