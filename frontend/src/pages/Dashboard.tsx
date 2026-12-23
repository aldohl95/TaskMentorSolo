import { useEffect, useRef, useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { readSide, saveSide } from '../api/side.ts';
import type { AuthResponse, Role, VerifyEmailResult } from '../api/schemas.ts';
import useAuth from '../auth/useAuth';
import AdminDashboard from '../components/AdminDashboard';
import AppFrame from '../components/AppFrame';
import MentorDashboard from '../components/MentorDashboard';
import StudentDashboard from '../components/StudentDashboard';
import { roleOf, START } from '../utils/addresses';
import { pendingCheckInCode } from '../utils/pendingCheckIn';
import useArrivalState from '../utils/useArrivalState';

const VERIFIED: Record<VerifyEmailResult, string> = {
  VERIFIED: 'Your email is verified',
  ALREADY_VERIFIED: 'Your email is already verified'
};

const startFor = (user: AuthResponse) => {
  if (user.roles.includes('ADMIN')) return START.ADMIN;
  if (user.roles.includes('STUDENT') && pendingCheckInCode()) return '/bookings';
  const side = readSide(user.userId);
  if (side && user.roles.includes(side)) return START[side];
  return START[user.roles.includes('STUDENT') ? 'STUDENT' : user.role];
};

export function StartPage() {
  const { user } = useAuth();
  const { state } = useLocation();
  return user && <Navigate to={startFor(user)} replace state={state} />;
}

function Dashboard() {
  const { user } = useAuth();
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const { emailVerified } = useArrivalState<{ emailVerified: VerifyEmailResult }>();
  const [arrival, setArrival] = useState(() =>
    emailVerified ? { address: pathname, notice: { kind: 'success' as const, text: VERIFIED[emailVerified] } } : null
  );
  if (arrival && arrival.address !== pathname) setArrival(null);

  const userId = user?.userId;
  const role = roleOf(pathname);
  const side = role && user?.roles.includes(role) ? role : null;

  const openedBy = useRef(userId);
  useEffect(() => {
    if (userId === undefined) return;
    if (openedBy.current !== userId) {
      openedBy.current = userId;
      navigate('/dashboard', { replace: true });
    } else if (side) {
      saveSide(userId, side);
    }
  }, [userId, side, navigate]);

  if (!user) return null;
  if (!side) return <StartPage />;

  const openSide = (next: Role) => navigate(START[next]);

  return (
    <AppFrame user={user} side={side} onSwitch={openSide}>
      {side === 'STUDENT' && <StudentDashboard key={userId} arrival={arrival} />}
      {side === 'MENTOR' && <MentorDashboard key={userId} arrival={arrival} />}
      {side === 'ADMIN' && <AdminDashboard key={userId} />}
    </AppFrame>
  );
}

export default Dashboard;
