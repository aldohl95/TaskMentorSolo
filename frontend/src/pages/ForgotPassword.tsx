import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import Field from '../components/Field';
import SignInFrame from '../components/SignInFrame';
import authService from '../services/authService';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
import { BAD_NOTICE, GOOD_NOTICE, LINK, MAIN_BUTTON } from '../utils/styles';

function ForgotPassword() {
  const [email, setEmail] = useState('');
  const [sent, setSent] = useState(false);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await authService.askForResetLink(email);
      setSent(true);
    } catch (err) {
      setError(getErrorMessage(err, 'Something went wrong. Please try again.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <SignInFrame title="Reset your password">
      {sent ? (
        <div role="status" className={GOOD_NOTICE}>
          If an account exists for that email, we've sent a link.
        </div>
      ) : (
        <form className="space-y-5" onSubmit={handleSubmit}>
          {error && <div role="alert" className={BAD_NOTICE}>{error}</div>}
          <Field label="Email address">
            <input
              name="email"
              type="email"
              autoComplete="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className={INPUT_CLASS}
              placeholder="you@example.com"
            />
          </Field>
          <button type="submit" disabled={loading} className={`${MAIN_BUTTON} w-full`}>
            {loading ? 'Sending...' : 'Send reset link'}
          </button>
        </form>
      )}
      <Link to="/login" className={LINK}>Back to sign in</Link>
    </SignInFrame>
  );
}

export default ForgotPassword;
