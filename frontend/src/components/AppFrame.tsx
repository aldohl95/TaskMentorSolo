import type { ReactNode } from 'react';
import { Link, NavLink } from 'react-router-dom';
import type { AuthResponse, Role } from '../api/schemas.ts';
import { MENU, PROFILE, SIDES } from '../utils/addresses';
import HelpLink from './HelpLink';
import LogoutButton from './LogoutButton';
import MenuIcon from './MenuIcon';
import Sunrise from './Sunrise';

interface AppFrameProps {
  user: AuthResponse;
  side: Role;
  onSwitch: (side: Role) => void;
  children: ReactNode;
}

function AppFrame({ user, side, onSwitch, children }: AppFrameProps) {
  const bothSides = SIDES.every(({ role }) => user.roles.includes(role));
  const profile = PROFILE[side];
  return (
    <div className="relative overflow-hidden min-h-screen bg-linear-to-b from-dawn to-sand pb-52 lg:pb-56">
      <Sunrise />
      <header className="relative flex items-center gap-x-6 gap-y-2 px-4 sm:px-8 py-3.5 lg:bg-white lg:border-b lg:border-line">
        <p className="text-xl font-extrabold tracking-tight">TaskMentor</p>
        <nav
          aria-label="Main"
          className="fixed z-20 inset-x-0 bottom-0 flex bg-white border-t border-line px-1.5 pt-1.5 pb-[max(0.5rem,env(safe-area-inset-bottom))] lg:static lg:flex-1 lg:gap-1 lg:border-0 lg:p-0"
        >
          {MENU[side].map(({ to, label, short, icon }) => (
            <NavLink
              key={to}
              to={to}
              className="flex-1 lg:flex-none min-h-13 lg:min-h-11 flex flex-col items-center justify-center gap-0.5 rounded-full lg:px-4 text-[0.8125rem] lg:text-base font-semibold text-mauve hover:text-ink lg:hover:bg-lilac aria-[current=page]:text-plum lg:aria-[current=page]:bg-ink lg:aria-[current=page]:text-white"
            >
              <MenuIcon icon={icon} />
              <span className={short ? 'sr-only lg:not-sr-only' : undefined}>{label}</span>
              {short && <span aria-hidden="true" className="lg:hidden">{short}</span>}
            </NavLink>
          ))}
        </nav>
        <div className="ml-auto flex items-center gap-2 sm:gap-3">
          {bothSides && (
            <div className="flex gap-0.5 rounded-full bg-lilac p-1">
              {SIDES.map(({ role, label }) => (
                <button
                  key={role}
                  type="button"
                  aria-pressed={side === role}
                  onClick={() => onSwitch(role)}
                  className="min-h-9 px-3.5 rounded-full text-sm font-semibold text-mauve aria-pressed:bg-white aria-pressed:text-ink"
                >
                  {label}
                </button>
              ))}
            </div>
          )}
          <span className="hidden xl:inline text-mauve">{user.email}</span>
          <div className={profile ? 'hidden lg:block' : undefined}>
            <LogoutButton
              label="Log out"
              className="min-h-11 px-3 rounded-full font-semibold text-mauve hover:bg-lilac hover:text-ink"
            />
          </div>
          {profile && (
            <Link
              to={profile}
              aria-label="My profile"
              className="size-11 rounded-full bg-peach hover:bg-peach-light flex items-center justify-center text-lg font-bold uppercase"
            >
              {user.email[0]}
            </Link>
          )}
        </div>
      </header>
      <main className="relative max-w-6xl mx-auto px-4 sm:px-8 pt-4 lg:pt-10">{children}</main>
      <footer className="relative max-w-6xl mx-auto px-4 sm:px-8 pt-10"><HelpLink /></footer>
    </div>
  );
}

export default AppFrame;
