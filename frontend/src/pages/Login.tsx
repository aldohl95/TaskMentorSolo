import { useState, type ChangeEvent, type FormEvent } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import useAuth from '../auth/useAuth';
import Field from '../components/Field';
import SignInFrame from '../components/SignInFrame';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
import { pendingVerification } from '../utils/pendingVerification';
import { BAD_NOTICE, GOOD_NOTICE, LINK, MAIN_BUTTON, WARNING_NOTICE } from '../utils/styles';
import useArrivalState from '../utils/useArrivalState';

function Login() {
  const navigate = useNavigate();
  const { login, sessionExpired } = useAuth();
  const { passwordChanged } = useArrivalState<{ passwordChanged: boolean }>();
  const [finishingVerification] = useState(() => pendingVerification() !== null);
  const [formData, setFormData] = useState({
    email: '',
    password: ''
  });
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleChange = (e: ChangeEvent<HTMLInputElement>) => {
    setFormData({
      ...formData,
      [e.target.name]: e.target.value
    });
  };

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setError('');
    setLoading(true);

    try {
      await login({ email: formData.email, password: formData.password });
      navigate('/dashboard', { replace: true });
    } catch (err) {
      setError(getErrorMessage(err, 'Invalid email or password'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <SignInFrame title="Welcome back">
      <form className="space-y-5" onSubmit={handleSubmit}>
        {passwordChanged && !error && (
          <div role="status" className={GOOD_NOTICE}>Password changed, please log in.</div>
        )}
        {finishingVerification && !passwordChanged && !error && (
          <div role="status" className={WARNING_NOTICE}>Log in to finish verifying your email.</div>
        )}
        {sessionExpired && !finishingVerification && !passwordChanged && !error && (
          <div role="status" className={WARNING_NOTICE}>Your session expired. Please sign in again.</div>
        )}
        {error && <div role="alert" className={BAD_NOTICE}>{error}</div>}
        <Field label="Email address">
          <input
            name="email"
            type="email"
            autoComplete="email"
            required
            value={formData.email}
            onChange={handleChange}
            className={INPUT_CLASS}
            placeholder="you@example.com"
          />
        </Field>
        <Field label="Password">
          <input
            name="password"
            type="password"
            autoComplete="current-password"
            required
            value={formData.password}
            onChange={handleChange}
            className={INPUT_CLASS}
            placeholder="Enter your password"
          />
        </Field>
        <button type="submit" disabled={loading} className={`${MAIN_BUTTON} w-full`}>
          {loading ? 'Signing in...' : 'Sign in'}
        </button>
        <div className="flex flex-wrap justify-between gap-3">
          <Link to="/forgot-password" className={LINK}>Forgot password?</Link>
          <Link to="/register" className={LINK}>Create an account</Link>
        </div>
      </form>
    </SignInFrame>
  );
}

export default Login;
