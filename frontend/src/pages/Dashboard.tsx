import { useState } from 'react';
import type { Role, UserId, VerifyEmailResult } from '../api/schemas.ts';
import useAuth from '../auth/useAuth';
import { readSide, saveSide } from '../api/side.ts';
import { pendingCheckInCode } from '../utils/pendingCheckIn';
import useArrivalState from '../utils/useArrivalState';
import NoticeBanner from '../components/NoticeBanner';
import StudentDashboard from '../components/StudentDashboard';
import AdminDashboard from '../components/AdminDashboard';
import LogoutButton from '../components/LogoutButton';
import MentorDashboard from '../components/MentorDashboard';

const LABEL: Record<Role, string> = { STUDENT: 'Student', MENTOR: 'Mentor', ADMIN: 'Admin' };

const VERIFIED: Record<VerifyEmailResult, string> = {
  VERIFIED: 'Your email is verified',
  ALREADY_VERIFIED: 'Your email is already verified'
};

function Dashboard() {
  const { emailVerified } = useArrivalState<{ emailVerified: VerifyEmailResult }>();
  // ProtectedRoute guarantees a user here; logging out re-renders the route and redirects.
  const { user } = useAuth();
  const bothSides = user !== null && user.roles.includes('STUDENT') && user.roles.includes('MENTOR');
  const [chosen, setChosen] = useState<{ userId: UserId; side: Role } | null>(() =>
    bothSides && pendingCheckInCode() !== null ? { userId: user.userId, side: 'STUDENT' } : null
  );
  if (!user) return null;
  const side = chosen?.userId === user.userId ? chosen.side : readSide(user.userId);
  const shown: Role = bothSides ? (side === 'MENTOR' ? 'MENTOR' : 'STUDENT') : user.role;

  const switchTo = (next: Role) => {
    saveSide(user.userId, next);
    setChosen({ userId: user.userId, side: next });
  };

  return (
    <div className="min-h-screen bg-gray-50">
      {/* Header */}
      <header className="bg-white shadow">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-4 flex justify-between items-center">
          <div>
            <h1 className="text-2xl font-bold text-gray-900">TaskMentor</h1>
            <p className="text-sm text-gray-600">
              {LABEL[shown]} Dashboard
            </p>
          </div>
          <div className="flex items-center space-x-4">
            {bothSides && (
              <div className="flex rounded-md border border-gray-300 overflow-hidden text-sm">
                {(['STUDENT', 'MENTOR'] as const).map((option) => (
                  <button
                    key={option}
                    type="button"
                    aria-pressed={shown === option}
                    onClick={() => switchTo(option)}
                    className={`px-3 py-1 ${shown === option ? 'bg-indigo-600 text-white' : 'bg-white text-gray-700'}`}
                  >
                    {LABEL[option]}
                  </button>
                ))}
              </div>
            )}
            <span className="text-sm text-gray-700">{user.email}</span>
            <LogoutButton
              label="Logout"
              className="px-4 py-2 bg-red-600 text-white rounded-md hover:bg-red-700 focus:outline-none focus:ring-2 focus:ring-red-500"
            />
          </div>
        </div>
      </header>

      {/* Main Content */}
      <main className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8">
        {emailVerified && <NoticeBanner notice={{ kind: 'success', text: VERIFIED[emailVerified] }} />}
        {shown === 'STUDENT' && <StudentDashboard key={user.userId} onApplied={() => switchTo('MENTOR')} />}
        {shown === 'MENTOR' && <MentorDashboard key={user.userId} />}
        {shown === 'ADMIN' && <AdminDashboard key={user.userId} />}
      </main>
    </div>
  );
}

export default Dashboard;