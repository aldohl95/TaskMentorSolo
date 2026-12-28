import { QueryClientProvider } from '@tanstack/react-query';
import { act, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { vi } from 'vitest';
import App from '../App';
import { createQueryClient } from '../api/queryClient.ts';
import { saveLogin } from '../api/session.ts';
import type { AuthResponse } from '../api/schemas.ts';
import { loginAs } from './data.ts';

export const openAppAt = (path: string, login: AuthResponse | null = null, { strict = false } = {}) => {
  const { pathname, search, hash } = window.location;
  if (path !== pathname + search + hash) window.history.replaceState(null, '', path);
  if (login) saveLogin(login);
  render(
    <QueryClientProvider client={createQueryClient()}>
      <App />
    </QueryClientProvider>,
    { reactStrictMode: strict }
  );
  return userEvent.setup();
};

export const openApp = (login: AuthResponse) => {
  const { pathname, search, hash } = window.location;
  return openAppAt(pathname + search + hash, login);
};

export const openAppAsStudent = (path = '/') => openAppAt(path, loginAs('STUDENT'));
export const openAppAsMentor = (path = '/') => openAppAt(path, loginAs('MENTOR'));

export const openTab = (user: ReturnType<typeof userEvent.setup>, name: string) =>
  user.click(within(screen.getByRole('banner')).getByRole('link', { name }));

export const pressFilter = (user: ReturnType<typeof userEvent.setup>, name: string) =>
  user.click(screen.getByRole('button', { name: new RegExp(`^${name}( \\(\\d+\\))?$`) }));

export const answerDialog = async (user: ReturnType<typeof userEvent.setup>, button: string, typed = '') => {
  const dialog = within(await screen.findByRole('dialog'));
  if (typed) await user.type(dialog.getByRole('textbox'), typed);
  await user.click(dialog.getByRole('button', { name: button }));
};

export const agreeToTheNotice = async (user: ReturnType<typeof userEvent.setup>) => {
  await user.click(screen.getByRole('checkbox', { name: 'I am 18 or older.' }));
  await user.click(screen.getByRole('button', { name: 'Read the tester privacy notice' }));
  await answerDialog(user, 'Close');
  await user.click(screen.getByRole('checkbox', { name: /^I have read the notice and agree/ }));
};

export const makeTimeSkippable = () => vi.useFakeTimers({ shouldAdvanceTime: true });

export const skipMinutes = (minutes: number) => act(() => vi.advanceTimersByTimeAsync(minutes * 60_000));
