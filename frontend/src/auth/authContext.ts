import { createContext } from 'react';
import type { AuthResponse, Role } from '../types/api.ts';
import type { Credentials } from '../services/authService';

export interface AuthContextValue {
  user: AuthResponse | null;
  login: (credentials: Credentials) => Promise<AuthResponse>;
  register: (details: Credentials & { role: Role }) => Promise<AuthResponse>;
  logout: () => void;
}

export const AuthContext = createContext<AuthContextValue | null>(null);
