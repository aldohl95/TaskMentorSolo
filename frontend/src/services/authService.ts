import { api } from '../api/client.ts';
import { AuthResponseSchema, EmailVerificationSchema, VerifyEmailResponseSchema, type AuthResponse, type Role } from '../api/schemas.ts';
import { clearLogin, readLogin, saveLogin } from '../api/session.ts';

export interface Credentials {
  email: string;
  password: string;
}

export interface SignUp extends Credentials {
  role: Role;
  adult: boolean;
  noticeVersion: number;
}

const signIn = async (url: string, body: object): Promise<AuthResponse> => {
  const login = await api.post(url, body, AuthResponseSchema, { needsLogin: false });
  saveLogin(login);
  return login;
};

const authService = {
  register: (details: SignUp) => signIn('/auth/register', details),
  login: (credentials: Credentials) => signIn('/auth/login', credentials),
  askForResetLink: async (email: string) => {
    await api.postWithoutReply('/auth/forgot-password', { email }, { needsLogin: false });
  },
  resetPassword: async (token: string, password: string) => {
    await api.postWithoutReply('/auth/reset-password', { token, password }, { needsLogin: false });
  },
  isEmailVerified: async () => (await api.get('/auth/email-verification', EmailVerificationSchema)).verified,
  sendVerificationEmail: () => api.postWithoutReply('/auth/email-verification', {}),
  verifyEmail: async (token: string) =>
    (await api.post('/auth/verify-email', { token }, VerifyEmailResponseSchema)).result,
  logout: () => api.postWithoutReply('/auth/logout', {}, { needsLogin: false }),
  forgetLogin: clearLogin,
  getCurrentUser: readLogin
};

export default authService;
