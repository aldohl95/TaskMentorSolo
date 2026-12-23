import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { emailVerifiedQuery } from '../api/queries.ts';
import type { AuthResponse } from '../api/schemas.ts';
import useAuth from '../auth/useAuth';
import getErrorMessage from '../utils/errorMessage';
import type { Notice } from '../utils/notice';
import { LINK, MAIN_BUTTON } from '../utils/styles';
import LogoutButton from './LogoutButton';
import NoticeBanner from './NoticeBanner';
import SendVerificationEmail from './SendVerificationEmail';
import SignInFrame from './SignInFrame';

function CheckYourEmail({ user: { userId, email } }: { user: AuthResponse }) {
  const navigate = useNavigate();
  const { markEmailVerified } = useAuth();
  const [notice, setNotice] = useState<Notice>(null);
  const { data: verified, refetch } = useQuery(emailVerifiedQuery(userId));

  useEffect(() => {
    if (verified) markEmailVerified(userId);
  }, [verified, userId, markEmailVerified]);

  useEffect(() => {
    const check = () => void refetch();
    window.addEventListener('focus', check);
    return () => window.removeEventListener('focus', check);
  }, [refetch]);

  const checkNow = async () => {
    setNotice(null);
    const { data, error } = await refetch();
    if (error) setNotice({ kind: 'error', text: getErrorMessage(error) });
    else if (!data) setNotice({ kind: 'error', text: 'Not verified yet. Open the link in the email first.' });
  };

  return (
    <SignInFrame title="Check your email">
      <p>
        We sent a link to <strong className="break-all">{email}</strong>. Open it to start using TaskMentor.
      </p>
      <div>
        <NoticeBanner notice={notice} />
        <button type="button" onClick={checkNow} className={`${MAIN_BUTTON} w-full`}>
          I&apos;ve verified
        </button>
      </div>
      <SendVerificationEmail label="Send another email" />
      <div className="flex flex-col items-start gap-3">
        <LogoutButton
          label="Wrong address? Log out and sign up again"
          className={`${LINK} text-left`}
          onLoggedOut={() => navigate('/register', { replace: true })}
        />
        <LogoutButton label="Log out" className={LINK} />
      </div>
    </SignInFrame>
  );
}

export default CheckYourEmail;
