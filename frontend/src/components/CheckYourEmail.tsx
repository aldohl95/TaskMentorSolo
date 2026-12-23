import { useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { emailVerifiedQuery } from '../api/queries.ts';
import type { AuthResponse } from '../api/schemas.ts';
import useAuth from '../auth/useAuth';
import getErrorMessage from '../utils/errorMessage';
import type { Notice } from '../utils/notice';
import LogoutButton from './LogoutButton';
import NoticeBanner from './NoticeBanner';
import SendVerificationEmail from './SendVerificationEmail';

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
    <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-blue-50 to-indigo-100 py-12 px-4 sm:px-6 lg:px-8">
      <div className="max-w-md w-full space-y-6 bg-white p-8 rounded-xl shadow-lg">
        <h2 className="mt-6 text-center text-3xl font-extrabold text-gray-900">Check your email</h2>
        <p className="text-center text-sm text-gray-600">
          We sent a link to <strong className="break-all">{email}</strong>. Open it to start using TaskMentor.
        </p>
        <div>
          <NoticeBanner notice={notice} />
          <button
            type="button"
            onClick={checkNow}
            className="w-full py-2 px-4 border border-transparent text-sm font-medium rounded-md text-white bg-indigo-600 hover:bg-indigo-700"
          >
            I&apos;ve verified
          </button>
        </div>
        <SendVerificationEmail label="Send another email" />
        <div className="text-center space-y-2">
          <LogoutButton
            label="Wrong address? Log out and sign up again"
            className="block w-full text-sm text-indigo-600 hover:text-indigo-500"
            onLoggedOut={() => navigate('/register', { replace: true })}
          />
          <LogoutButton label="Log out" className="block w-full text-sm text-indigo-600 hover:text-indigo-500" />
        </div>
      </div>
    </div>
  );
}

export default CheckYourEmail;
