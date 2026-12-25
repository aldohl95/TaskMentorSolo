import { useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import useAuth from '../auth/useAuth';
import Field from '../components/Field';
import SignInFrame from '../components/SignInFrame';
import authService from '../services/authService';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
import newPasswordProblem, { PASSWORD_HINT } from '../utils/newPassword';
import { isRefusedLink } from '../utils/refused';
import { BAD_NOTICE, HINT, LINK, MAIN_BUTTON } from '../utils/styles';
import { removeTokenFromAddress, tokenInAddress } from '../utils/tokenInAddress';

function ResetPassword() {
  const navigate = useNavigate();
  const { forgetLogin } = useAuth();
  const [token] = useState(tokenInAddress);
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [refused, setRefused] = useState(token === '');
  const [loading, setLoading] = useState(false);

  useEffect(removeTokenFromAddress, []);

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
      forgetLogin();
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
    <Field label={label}>
      <input
        name={id}
        aria-describedby={id === 'password' ? 'password-hint' : undefined}
        type="password"
        autoComplete="new-password"
        required
        value={value}
        onChange={(e) => onChange(e.target.value)}
        className={INPUT_CLASS}
      />
    </Field>
  );

  return (
    <SignInFrame title="Set a new password">
      {refused ? (
        <div role="alert" className={BAD_NOTICE}>
          This link has expired or was already used.
          <Link to="/forgot-password" className="block mt-2 font-semibold underline">
            Ask for a new link
          </Link>
        </div>
      ) : (
        <form className="space-y-5" onSubmit={handleSubmit}>
          {error && <div role="alert" className={BAD_NOTICE}>{error}</div>}
          {field('password', 'New password', password, setPassword)}
          <p id="password-hint" className={HINT}>{PASSWORD_HINT}</p>
          {field('confirmPassword', 'Confirm new password', confirmPassword, setConfirmPassword)}
          <button type="submit" disabled={loading} className={`${MAIN_BUTTON} w-full`}>
            {loading ? 'Saving...' : 'Set new password'}
          </button>
        </form>
      )}
      <Link to="/login" className={LINK}>Back to sign in</Link>
    </SignInFrame>
  );
}

export default ResetPassword;
