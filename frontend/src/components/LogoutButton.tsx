import { useState } from 'react';
import useAuth from '../auth/useAuth';

interface LogoutButtonProps {
  label: string;
  className: string;
  onLoggedOut?: () => void;
}

function LogoutButton({ label, className, onLoggedOut }: LogoutButtonProps) {
  const { logout, loggingOut } = useAuth();
  const [failed, setFailed] = useState(false);

  const askServer = async () => {
    setFailed(false);
    try {
      await logout();
    } catch {
      setFailed(true);
      return;
    }
    onLoggedOut?.();
  };

  return (
    <>
      {failed && (
        <p role="alert" className="text-sm font-semibold text-danger">
          Couldn&apos;t log you out. Check your connection and try again.
        </p>
      )}
      <button type="button" onClick={askServer} disabled={loggingOut} className={`${className} disabled:opacity-50`}>
        {label}
      </button>
    </>
  );
}

export default LogoutButton;
