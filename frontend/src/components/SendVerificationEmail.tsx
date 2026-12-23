import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import useAuth from '../auth/useAuth';
import authService from '../services/authService';
import getErrorMessage from '../utils/errorMessage';
import { isConflict } from '../utils/refused';
import type { Notice } from '../utils/notice';
import NoticeBanner from './NoticeBanner';

function SendVerificationEmail({ label }: { label: string }) {
  const navigate = useNavigate();
  const { user, markEmailVerified } = useAuth();
  const [notice, setNotice] = useState<Notice>(null);
  const [sending, setSending] = useState(false);

  const send = async () => {
    setNotice(null);
    setSending(true);
    try {
      await authService.sendVerificationEmail();
      setNotice({ kind: 'success', text: 'Email sent. It can take a minute to arrive.' });
    } catch (err) {
      if (isConflict(err)) {
        if (user) markEmailVerified(user.userId);
        navigate('/dashboard', { replace: true });
        return;
      }
      setNotice({ kind: 'error', text: getErrorMessage(err) });
    } finally {
      setSending(false);
    }
  };

  return (
    <div>
      <NoticeBanner notice={notice} />
      <button
        type="button"
        onClick={send}
        disabled={sending}
        className="w-full py-2 px-4 border border-gray-300 text-sm font-medium rounded-md text-gray-700 bg-white hover:bg-gray-50 disabled:opacity-50"
      >
        {label}
      </button>
    </div>
  );
}

export default SendVerificationEmail;
