import { QueryClientProvider } from '@tanstack/react-query';
import { act, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import App from '../App';
import { createQueryClient } from '../api/queryClient.ts';
import { saveLogin } from '../api/session.ts';
import type { AuthResponse } from '../api/schemas.ts';
import { loginAs } from './data.ts';

export const openApp = (login: AuthResponse) => {
  saveLogin(login);
  render(
    <QueryClientProvider client={createQueryClient()}>
      <App />
    </QueryClientProvider>
  );
  return userEvent.setup();
};

export const openAppAsStudent = () => openApp(loginAs('STUDENT'));
export const openAppAsMentor = () => openApp(loginAs('MENTOR'));

export const openTab = (user: ReturnType<typeof userEvent.setup>, name: string) =>
  user.click(screen.getByRole('button', { name }));

export const makeTimeSkippable = () => vi.useFakeTimers({ shouldAdvanceTime: true });

export const skipMinutes = (minutes: number) => act(() => vi.advanceTimersByTimeAsync(minutes * 60_000));
