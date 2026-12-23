import { useCallback, useEffect, useRef, useState } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import useAuth from '../auth/useAuth';
import LogoutButton from '../components/LogoutButton';
import SendVerificationEmail from '../components/SendVerificationEmail';
import SignInFrame from '../components/SignInFrame';
import authService from '../services/authService';
import type { AuthResponse } from '../api/schemas.ts';
import getErrorMessage from '../utils/errorMessage';
import { forgetVerification, pendingVerification, rememberVerification } from '../utils/pendingVerification';
import { isConflict, isRefusedLink } from '../utils/refused';
import { BAD_NOTICE, LINK, MAIN_BUTTON } from '../utils/styles';
import { removeTokenFromAddress, tokenInAddress } from '../utils/tokenInAddress';

type Problem = { kind: 'refused' } | { kind: 'otherAccount' | 'failed'; text: string };

function VerifyLink({ token, user }: { token: string | null; user: AuthResponse }) {
  const navigate = useNavigate();
  const { markEmailVerified } = useAuth();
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
    <SignInFrame title="Verify your email">
      {!problem && <p role="status" className="text-mauve">Verifying your email...</p>}
      {problem && (
        <div role="alert" className={BAD_NOTICE}>
          {problem.kind === 'refused' ? 'This link has expired or was already used.' : problem.text}
        </div>
      )}
      {problem?.kind === 'refused' && <SendVerificationEmail label="Send a new link" />}
      {problem?.kind === 'otherAccount' && <LogoutButton label="Log out" className={`${MAIN_BUTTON} w-full`} />}
      {problem?.kind === 'failed' && (
        <button type="button" onClick={verify} className={`${MAIN_BUTTON} w-full`}>
          Try again
        </button>
      )}
      {problem && (
        <Link to="/dashboard" onClick={forgetVerification} className={LINK}>
          Go to your dashboard
        </Link>
      )}
    </SignInFrame>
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
