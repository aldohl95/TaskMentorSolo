import type { ReactNode } from 'react';
import { Navigate } from 'react-router-dom';
import CheckYourEmail from '../components/CheckYourEmail';
import { pendingVerification } from '../utils/pendingVerification';
import useAuth from './useAuth';

export default function ProtectedRoute({ children }: { children: ReactNode }) {
  const { user } = useAuth();

  if (!user) return <Navigate to="/login" replace />;
  if (pendingVerification()) return <Navigate to="/verify-email" replace />;
  if (!user.emailVerified) return <CheckYourEmail user={user} />;
  return children;
}
