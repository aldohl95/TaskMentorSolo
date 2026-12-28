import { useState, type ChangeEvent, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import useAuth from '../auth/useAuth';
import Dialog from '../components/Dialog';
import Field from '../components/Field';
import SignInFrame from '../components/SignInFrame';
import TesterNotice from '../components/TesterNotice';
import { SIDES } from '../utils/addresses';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
import newPasswordProblem, { PASSWORD_HINT } from '../utils/newPassword';
import { BAD_NOTICE, HINT, LINK, MAIN_BUTTON, QUIET_BUTTON } from '../utils/styles';
import { NOTICE_VERSION } from '../utils/testerNotice';
import type { Role } from '../api/schemas.ts';

function Register() {
  const { register } = useAuth();
  const [formData, setFormData] = useState<{ email: string; password: string; confirmPassword: string; role: Role }>({
    email: '',
    password: '',
    confirmPassword: '',
    role: 'STUDENT'
  });
  const [adult, setAdult] = useState(false);
  const [showNotice, setShowNotice] = useState(false);
  const [noticeOpened, setNoticeOpened] = useState(false);
  const [agreed, setAgreed] = useState(false);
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

    const problem = newPasswordProblem(formData.password, formData.confirmPassword);
    if (problem) {
      setError(problem);
      return;
    }
    if (!agreed) {
      setError('Read the tester privacy notice and agree to it first.');
      return;
    }

    setLoading(true);

    try {
      await register({ email: formData.email, password: formData.password, role: formData.role, adult, noticeVersion: NOTICE_VERSION });
    } catch (err) {
      setError(getErrorMessage(err, 'Registration failed'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <SignInFrame title="Create your account">
      <form className="space-y-5" onSubmit={handleSubmit}>
        {error && <div role="alert" className={BAD_NOTICE}>{error}</div>}
        <fieldset>
          <legend className="font-semibold mb-1.5">I am a</legend>
          <div className="flex gap-3">
            {SIDES.map(({ role, label }) => (
              <label
                key={role}
                className="flex-1 flex items-center gap-2.5 min-h-13 px-4 rounded-2xl border-[1.5px] border-edge font-semibold cursor-pointer has-checked:border-plum has-checked:bg-lilac"
              >
                <input
                  type="radio"
                  name="role"
                  value={role}
                  checked={formData.role === role}
                  onChange={handleChange}
                  className="size-4.5"
                />
                {label}
              </label>
            ))}
          </div>
        </fieldset>
        <Field label="Email address">
          <input
            name="email"
            aria-describedby="email-hint"
            type="email"
            autoComplete="email"
            required
            value={formData.email}
            onChange={handleChange}
            className={INPUT_CLASS}
            placeholder="you@example.com"
          />
        </Field>
        <p id="email-hint" className={HINT}>Use your college email.</p>
        <Field label="Password">
          <input
            name="password"
            aria-describedby="password-hint"
            type="password"
            autoComplete="new-password"
            required
            value={formData.password}
            onChange={handleChange}
            className={INPUT_CLASS}
          />
        </Field>
        <p id="password-hint" className={HINT}>{PASSWORD_HINT}</p>
        <Field label="Confirm password">
          <input
            name="confirmPassword"
            type="password"
            autoComplete="new-password"
            required
            value={formData.confirmPassword}
            onChange={handleChange}
            className={INPUT_CLASS}
            placeholder="Type it again"
          />
        </Field>
        <div className="space-y-3">
          <label className="flex items-start gap-2.5">
            <input
              type="checkbox"
              required
              checked={adult}
              onChange={(e) => setAdult(e.target.checked)}
              className="size-4.5 mt-1 shrink-0"
            />
            <span>I am 18 or older.</span>
          </label>
          <button
            type="button"
            onClick={() => {
              setShowNotice(true);
              setNoticeOpened(true);
            }}
            className={`${QUIET_BUTTON} w-full`}
          >
            Read the tester privacy notice
          </button>
          <label className={`flex items-start gap-2.5 ${noticeOpened ? '' : 'text-mauve'}`}>
            <input
              type="checkbox"
              required
              disabled={!noticeOpened}
              aria-describedby={noticeOpened ? undefined : 'agree-hint'}
              checked={agreed}
              onChange={(e) => setAgreed(e.target.checked)}
              className="size-4.5 mt-1 shrink-0"
            />
            <span>I have read the notice and agree to take part in the test and to the collection and use of my information as described.</span>
          </label>
          {!noticeOpened && <p id="agree-hint" className="text-sm text-mauve">Open the notice to unlock this box.</p>}
        </div>
        <button type="submit" disabled={loading} className={`${MAIN_BUTTON} w-full`}>
          {loading ? 'Creating account...' : 'Create account'}
        </button>
        <p className="text-sm text-mauve">By creating an account, you agree to the rules in Help and privacy below.</p>
        <Link to="/login" className={LINK}>Already have an account? Sign in</Link>
      </form>
      {showNotice && (
        <Dialog title="Tester privacy notice" onClose={() => setShowNotice(false)}>
          <p tabIndex={-1} className="mb-3 outline-none">When you’ve read this, close it and tick the box to agree.</p>
          <TesterNotice />
          <button type="button" onClick={() => setShowNotice(false)} className={`${MAIN_BUTTON} w-full mt-5`}>Close</button>
        </Dialog>
      )}
    </SignInFrame>
  );
}

export default Register;
