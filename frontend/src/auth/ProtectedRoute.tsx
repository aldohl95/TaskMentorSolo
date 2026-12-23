import { useMemo, type ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import CheckYourEmail from '../components/CheckYourEmail';
import { pendingVerification } from '../utils/pendingVerification';
import useAuth from './useAuth';

export default function ProtectedRoute({ children }: { children: ReactNode }) {
  const { user, lastUserId } = useAuth();
  const { pathname } = useLocation();
  const leftAt = useMemo(() => ({ from: pathname, lastUserId }), [pathname, lastUserId]);

  if (!user) return <Navigate to="/login" replace state={leftAt} />;
  if (pendingVerification()) return <Navigate to="/verify-email" replace />;
  if (!user.emailVerified) return <CheckYourEmail user={user} />;
  return children;
}
