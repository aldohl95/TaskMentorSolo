import { createContext } from 'react';
import type { AuthResponse, Role, UserId } from '../api/schemas.ts';
import type { Credentials, SignUp } from '../services/authService';

export interface AuthContextValue {
  user: AuthResponse | null;
  lastUserId: UserId | null;
  sessionExpired: boolean;
  loggingOut: boolean;
  login: (credentials: Credentials) => Promise<AuthResponse>;
  register: (details: SignUp) => Promise<AuthResponse>;
  logout: () => Promise<void>;
  forgetLogin: () => void;
  addRole: (role: Role) => void;
  markEmailVerified: (userId: UserId) => void;
}

export const AuthContext = createContext<AuthContextValue | null>(null);
