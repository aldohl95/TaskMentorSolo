import axios from 'axios';
import type { AuthResponse, Role } from '../types/api.ts';

const API_URL = 'http://localhost:8080/api/auth';

const register = async (email: string, password: string, role: Role): Promise<AuthResponse> => {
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

const login = async (email: string, password: string): Promise<AuthResponse> => {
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
    const payload = JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/')));
    return typeof payload.exp === 'number' && payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
};

// Returns the stored user, or null if storage is empty, corrupt, or the token has expired.
const getCurrentUser = (): AuthResponse | null => {
  try {
    const user = JSON.parse(localStorage.getItem('user') ?? 'null') as AuthResponse | null;
    if (!user?.token || isTokenExpired(user.token)) {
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