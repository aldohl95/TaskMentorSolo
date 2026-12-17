import { api } from '../api/client.ts';
import { AuthResponseSchema, type AuthResponse, type Role } from '../api/schemas.ts';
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
  logout: clearLogin,
  getCurrentUser: readLogin
};

export default authService;
