import { useState, type ChangeEvent, type FormEvent } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import useAuth from '../auth/useAuth';
import Field from '../components/Field';
import SignInFrame from '../components/SignInFrame';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
import newPasswordProblem from '../utils/newPassword';
import { BAD_NOTICE, LINK, MAIN_BUTTON } from '../utils/styles';
import type { Role } from '../api/schemas.ts';

const ACCOUNT_TYPES: { role: Role; label: string }[] = [
  { role: 'STUDENT', label: 'Student' },
  { role: 'MENTOR', label: 'Mentor' }
];

function Register() {
  const navigate = useNavigate();
  const { register } = useAuth();
  const [formData, setFormData] = useState<{ email: string; password: string; confirmPassword: string; role: Role }>({
    email: '',
    password: '',
    confirmPassword: '',
    role: 'STUDENT'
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

    const problem = newPasswordProblem(formData.password, formData.confirmPassword);
    if (problem) {
      setError(problem);
      return;
    }

    setLoading(true);

    try {
      await register({ email: formData.email, password: formData.password, role: formData.role });
      navigate('/dashboard', { replace: true });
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
            {ACCOUNT_TYPES.map(({ role, label }) => (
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
            autoComplete="new-password"
            required
            value={formData.password}
            onChange={handleChange}
            className={INPUT_CLASS}
            placeholder="At least 6 characters"
          />
        </Field>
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
        <button type="submit" disabled={loading} className={`${MAIN_BUTTON} w-full`}>
          {loading ? 'Creating account...' : 'Create account'}
        </button>
        <Link to="/login" className={LINK}>Already have an account? Sign in</Link>
      </form>
    </SignInFrame>
  );
}

export default Register;
