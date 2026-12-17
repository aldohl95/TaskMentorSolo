import { createContext } from 'react';
import type { AuthResponse, Role } from '../types/api.ts';

export interface AuthContextValue {
  user: AuthResponse | null;
  login: (email: string, password: string) => Promise<AuthResponse>;
  register: (email: string, password: string, role: Role) => Promise<AuthResponse>;
  logout: () => void;
}

export const AuthContext = createContext<AuthContextValue | null>(null);
