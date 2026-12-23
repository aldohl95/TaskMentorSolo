import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import useAuth from '../auth/useAuth';
import SendVerificationEmail from '../components/SendVerificationEmail';
import authService from '../services/authService';
import type { AuthResponse } from '../api/schemas.ts';
import getErrorMessage from '../utils/errorMessage';
import { forgetVerification, pendingVerification, rememberVerification } from '../utils/pendingVerification';
import { isConflict, isRefusedLink } from '../utils/refused';
import { removeTokenFromAddress, tokenInAddress } from '../utils/tokenInAddress';

type Problem = { kind: 'refused' } | { kind: 'otherAccount' | 'failed'; text: string };

function VerifyLink({ token, user }: { token: string | null; user: AuthResponse }) {
  const navigate = useNavigate();
  const { logout, markEmailVerified } = useAuth();
  const [problem, setProblem] = useState<Problem | null>(token ? null : { kind: 'refused' });
  const sent = useRef(false);
  const { userId } = user;

  const verify = useCallback(async () => {
    if (!token) return;
    setProblem(null);
    try {
      const result = await authService.verifyEmail(token);
      forgetVerification();
      markEmailVerified(userId);
      navigate('/dashboard', { replace: true, state: { emailVerified: result } });
    } catch (err) {
      if (isRefusedLink(err)) {
        forgetVerification();
        setProblem({ kind: 'refused' });
      } else if (isConflict(err)) {
        forgetVerification();
        setProblem({ kind: 'otherAccount', text: getErrorMessage(err) });
      } else {
        setProblem({ kind: 'failed', text: getErrorMessage(err) });
      }
    }
  }, [token, userId, navigate, markEmailVerified]);

  useEffect(() => {
    if (sent.current) return;
    sent.current = true;
    void verify();
  }, [verify]);

  if (!token && user.emailVerified) return <Navigate to="/dashboard" replace />;

  return (
    <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-blue-50 to-indigo-100 py-12 px-4 sm:px-6 lg:px-8">
      <div className="max-w-md w-full space-y-6 bg-white p-8 rounded-xl shadow-lg">
        <h2 className="mt-6 text-center text-3xl font-extrabold text-gray-900">Verify your email</h2>
        {!problem && (
          <p role="status" className="text-center text-sm text-gray-600">
            Verifying your email...
          </p>
        )}
        {problem && (
          <div role="alert" className="bg-red-50 border border-red-400 text-red-700 px-4 py-3 rounded">
            {problem.kind === 'refused' ? 'This link has expired or was already used.' : problem.text}
          </div>
        )}
        {problem?.kind === 'refused' && <SendVerificationEmail label="Send a new link" />}
        {problem?.kind === 'otherAccount' && (
          <button
            type="button"
            onClick={logout}
            className="w-full py-2 px-4 text-sm font-medium rounded-md text-white bg-indigo-600 hover:bg-indigo-700"
          >
            Log out
          </button>
        )}
        {problem?.kind === 'failed' && (
          <button
            type="button"
            onClick={verify}
            className="w-full py-2 px-4 text-sm font-medium rounded-md text-white bg-indigo-600 hover:bg-indigo-700"
          >
            Try again
          </button>
        )}
        {problem && (
          <div className="text-center">
            <Link
              to="/dashboard"
              onClick={forgetVerification}
              className="text-sm text-indigo-600 hover:text-indigo-500"
            >
              Go to your dashboard
            </Link>
          </div>
        )}
      </div>
    </div>
  );
}

function VerifyEmail() {
  const { user } = useAuth();
  const location = useLocation();
  const [waiting] = useState(pendingVerification);
  const token = tokenInAddress(location.hash) || waiting;

  useEffect(() => {
    if (token) rememberVerification(token);
  }, [token]);

  useEffect(removeTokenFromAddress, [location]);

  if (!user) return <Navigate to="/login" replace />;
  return <VerifyLink key={token} token={token} user={user} />;
}

export default VerifyEmail;
