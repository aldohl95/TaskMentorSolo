import { api } from '../api/client.ts';
import { AuthResponseSchema, EmailVerificationSchema, VerifyEmailResponseSchema, type AuthResponse, type Role } from '../api/schemas.ts';
import { clearLogin, readLogin, saveLogin } from '../api/session.ts';

export interface Credentials {
  email: string;
  password: string;
}

const signIn = async (url: string, body: object): Promise<AuthResponse> => {
  const login = await api.post(url, body, AuthResponseSchema, { signedIn: false });
  saveLogin(login);
  return login;
};

const authService = {
  register: (details: Credentials & { role: Role }) => signIn('/auth/register', details),
  login: (credentials: Credentials) => signIn('/auth/login', credentials),
  askForResetLink: async (email: string) => {
    await api.postWithoutReply('/auth/forgot-password', { email }, { signedIn: false });
  },
  resetPassword: async (token: string, password: string) => {
    await api.postWithoutReply('/auth/reset-password', { token, password }, { signedIn: false });
  },
  isEmailVerified: async () => (await api.get('/auth/email-verification', EmailVerificationSchema)).verified,
  sendVerificationEmail: () => api.postWithoutReply('/auth/email-verification', {}),
  verifyEmail: async (token: string) =>
    (await api.post('/auth/verify-email', { token }, VerifyEmailResponseSchema)).result,
  logout: clearLogin,
  getCurrentUser: readLogin
};

export default authService;
