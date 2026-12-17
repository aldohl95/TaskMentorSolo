import axios from 'axios';
import { isRole, type AuthResponse, type Role } from '../types/api.ts';

const API_URL = 'http://localhost:8080/api/auth';

export interface Credentials {
  email: string;
  password: string;
}

const register = async ({ email, password, role }: Credentials & { role: Role }): Promise<AuthResponse> => {
  const response = await axios.post<AuthResponse>(`${API_URL}/register`, {
    email,
    password,
    role
  });
  if (response.data.token) {
    localStorage.setItem('user', JSON.stringify(response.data));
  }
  return response.data;
};

const login = async ({ email, password }: Credentials): Promise<AuthResponse> => {
  const response = await axios.post<AuthResponse>(`${API_URL}/login`, {
    email,
    password
  });
  if (response.data.token) {
    localStorage.setItem('user', JSON.stringify(response.data));
  }
  return response.data;
};

const logout = () => {
  localStorage.removeItem('user');
};

const isTokenExpired = (token: string) => {
  try {
    const encoded = token.split('.')[1];
    if (encoded === undefined) return true;
    const payload: unknown = JSON.parse(atob(encoded.replace(/-/g, '+').replace(/_/g, '/')));
    if (typeof payload !== 'object' || payload === null) return true;
    return 'exp' in payload && typeof payload.exp === 'number' && payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
};

const isStoredUser = (value: unknown): value is AuthResponse =>
  typeof value === 'object' &&
  value !== null &&
  'token' in value && typeof value.token === 'string' && value.token !== '' &&
  'email' in value && typeof value.email === 'string' &&
  'role' in value && isRole(value.role) &&
  'roles' in value && Array.isArray(value.roles) && value.roles.every(isRole) &&
  'userId' in value && typeof value.userId === 'number';

// Returns the stored user, or null if storage is empty, corrupt, or the token has expired.
const getCurrentUser = (): AuthResponse | null => {
  try {
    const user: unknown = JSON.parse(localStorage.getItem('user') ?? 'null');
    if (!isStoredUser(user) || isTokenExpired(user.token)) {
      localStorage.removeItem('user');
      return null;
    }
    return user;
  } catch {
    localStorage.removeItem('user');
    return null;
  }
};

const authService = {
  register,
  login,
  logout,
  getCurrentUser
};

export default authService;
