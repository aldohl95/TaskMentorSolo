import { useQueryClient } from '@tanstack/react-query';
import { useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { flushSync } from 'react-dom';
import authService from '../services/authService';
import { onSessionExpired } from '../api/client.ts';
import { onLoginChangedInAnotherTab, saveLogin } from '../api/session.ts';
import { forgetCheckInCode } from '../utils/pendingCheckIn';
import { forgetVerification } from '../utils/pendingVerification';
import { AuthContext } from './authContext';
import type { Credentials } from '../services/authService';
import type { AuthResponse, Role, UserId } from '../api/schemas.ts';

export default function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  // Read storage synchronously so the very first render already knows who is
  // logged in. Reading it in a useEffect caused a redirect to /login on refresh.
  const [user, setUser] = useState(() => authService.getCurrentUser());
  const [lastUserId, setLastUserId] = useState(user?.userId ?? null);
  const [sessionExpired, setSessionExpired] = useState(false);
  const [loggingOut, setLoggingOut] = useState(false);

  useEffect(
    () =>
      onSessionExpired(() => {
        setUser(null);
        setSessionExpired(true);
        queryClient.clear();
      }),
    [queryClient]
  );

  if (user && user.userId !== lastUserId) setLastUserId(user.userId);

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

  const updateUser = useCallback((change: (current: AuthResponse) => AuthResponse) => {
    setUser((current) => {
      const updated = current && change(current);
      if (updated && updated !== current) saveLogin(updated);
      return updated;
    });
  }, []);

  const addRole = useCallback(
    (role: Role) =>
      updateUser((current) =>
        current.roles.includes(role) ? current : { ...current, roles: [...current.roles, role] }
      ),
    [updateUser]
  );

  const markEmailVerified = useCallback(
    (verifiedUser: UserId) =>
      updateUser((current) =>
        current.userId !== verifiedUser || current.emailVerified ? current : { ...current, emailVerified: true }
      ),
    [updateUser]
  );

  const forgetLogin = useCallback(() => {
    authService.forgetLogin();
    forgetCheckInCode();
    forgetVerification();
    setUser(null);
    setSessionExpired(false);
    queryClient.clear();
  }, [queryClient]);

  const logout = useCallback(async () => {
    setLoggingOut(true);
    try {
      await authService.logout();
      // Finish logging out before the caller navigates, or ProtectedRoute's redirect to /login wins.
      flushSync(forgetLogin);
    } finally {
      setLoggingOut(false);
    }
  }, [forgetLogin]);

  const value = useMemo(
    () => ({ user, lastUserId, sessionExpired, loggingOut, login, register, logout, forgetLogin, addRole, markEmailVerified }),
    [user, lastUserId, sessionExpired, loggingOut, login, register, logout, forgetLogin, addRole, markEmailVerified]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
