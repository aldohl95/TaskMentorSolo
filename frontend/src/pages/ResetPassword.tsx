import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import useAuth from '../auth/useAuth';
import authService from '../services/authService';
import getErrorMessage from '../utils/errorMessage';
import newPasswordProblem from '../utils/newPassword';
import { isRefusedLink } from '../utils/refused';

const tokenInAddress = () => new URLSearchParams(window.location.hash.slice(1)).get('token') ?? '';

function ResetPassword() {
  const navigate = useNavigate();
  const { logout } = useAuth();
  const [token] = useState(tokenInAddress);
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [refused, setRefused] = useState(token === '');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (window.location.hash) {
      window.history.replaceState(window.history.state, '', window.location.pathname + window.location.search);
    }
  }, []);

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setError('');
    const problem = newPasswordProblem(password, confirmPassword);
    if (problem) {
      setError(problem);
      return;
    }
    setLoading(true);
    try {
      await authService.resetPassword(token, password);
      logout();
      navigate('/login', { replace: true, state: { passwordChanged: true } });
    } catch (err) {
      if (isRefusedLink(err)) {
        setRefused(true);
      } else {
        setError(getErrorMessage(err, 'Something went wrong. Please try again.'));
      }
      setLoading(false);
    }
  };

  const field = (id: string, label: string, value: string, onChange: (value: string) => void) => (
    <div>
      <label htmlFor={id} className="block text-sm font-medium text-gray-700">
        {label}
      </label>
      <input
        id={id}
        name={id}
        type="password"
        required
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className="mt-1 appearance-none relative block w-full px-3 py-2 border border-gray-300 placeholder-gray-500 text-gray-900 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500 sm:text-sm"
      />
    </div>
  );

  return (
    <div className="min-h-screen flex items-center justify-center bg-gradient-to-br from-blue-50 to-indigo-100 py-12 px-4 sm:px-6 lg:px-8">
      <div className="max-w-md w-full space-y-8 bg-white p-8 rounded-xl shadow-lg">
        <h2 className="mt-6 text-center text-3xl font-extrabold text-gray-900">Set a new password</h2>
        {refused ? (
          <div role="alert" className="bg-red-50 border border-red-400 text-red-700 px-4 py-3 rounded">
            This link has expired or was already used.
            <Link to="/forgot-password" className="block mt-2 font-medium underline">
              Ask for a new link
            </Link>
          </div>
        ) : (
          <form className="mt-8 space-y-6" onSubmit={handleSubmit}>
            {error && (
              <div className="bg-red-50 border border-red-400 text-red-700 px-4 py-3 rounded relative">{error}</div>
            )}
            <div className="space-y-4">
              {field('password', 'New password', password, setPassword)}
              {field('confirmPassword', 'Confirm new password', confirmPassword, setConfirmPassword)}
            </div>
            <button
              type="submit"
              disabled={loading}
              className="w-full flex justify-center py-2 px-4 border border-transparent text-sm font-medium rounded-md text-white bg-indigo-600 hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-offset-2 focus:ring-indigo-500 disabled:opacity-50"
            >
              {loading ? 'Saving...' : 'Set new password'}
            </button>
          </form>
        )}
        <div className="text-center">
          <Link to="/login" className="text-sm text-indigo-600 hover:text-indigo-500">
            Back to sign in
          </Link>
        </div>
      </div>
    </div>
  );
}

export default ResetPassword;
