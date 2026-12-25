export const PASSWORD_HINT = 'At least 12 characters. Three or four random words work well.';

export default function newPasswordProblem(password: string, confirmPassword: string): string | null {
  if (password !== confirmPassword) return 'Passwords do not match';
  if (password.length < 12) return 'Password must be at least 12 characters';
  return null;
}
