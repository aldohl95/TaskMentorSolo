import { useQueryClient } from '@tanstack/react-query';
import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import authService from '../services/authService';
import { onSessionExpired } from '../api/client.ts';
import { onLoginChangedInAnotherTab } from '../api/session.ts';
import { AuthContext } from './authContext';
import type { Credentials } from '../services/authService';
import type { Role } from '../api/schemas.ts';

export default function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  // Read storage synchronously so the very first render already knows who is
  // logged in. Reading it in a useEffect caused a redirect to /login on refresh.
  const [user, setUser] = useState(() => authService.getCurrentUser());
  const [sessionExpired, setSessionExpired] = useState(false);

  useEffect(
    () =>
      onSessionExpired(() => {
        setUser(null);
        setSessionExpired(true);
        queryClient.clear();
      }),
    [queryClient]
  );

  const userId = user?.userId;
  useEffect(
    () =>
      onLoginChangedInAnotherTab((login) => {
        if (login?.userId !== userId) queryClient.clear();
        setUser(login);
        setSessionExpired(false);
      }),
    [queryClient, userId]
  );

  const login = useCallback(async (credentials: Credentials) => {
    const loggedIn = await authService.login(credentials);
    setUser(loggedIn);
    setSessionExpired(false);
    return loggedIn;
  }, []);

  const register = useCallback(async (details: Credentials & { role: Role }) => {
    const registered = await authService.register(details);
    setUser(registered);
    setSessionExpired(false);
    return registered;
  }, []);

  const logout = useCallback(() => {
    authService.logout();
    setUser(null);
    setSessionExpired(false);
    queryClient.clear();
  }, [queryClient]);

  const value = useMemo(
    () => ({ user, sessionExpired, login, register, logout }),
    [user, sessionExpired, login, register, logout]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
