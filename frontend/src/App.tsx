import { useEffect, type ReactNode } from 'react';
import { BrowserRouter as Router, Routes, Route, Navigate, useNavigate, useParams } from 'react-router-dom';
import Register from './pages/Register';
import Help from './pages/Help';
import Login from './pages/Login';
import ForgotPassword from './pages/ForgotPassword';
import ResetPassword from './pages/ResetPassword';
import VerifyEmail from './pages/VerifyEmail';
import Dashboard, { StartPage } from './pages/Dashboard';
import AuthProvider from './auth/AuthProvider';
import ProtectedRoute from './auth/ProtectedRoute';
import useAuth from './auth/useAuth';
import CrashCatcher from './components/CrashCatcher';
import type { UserId } from './api/schemas.ts';
import { roleOf } from './utils/addresses';
import { rememberCheckInCode } from './utils/pendingCheckIn';
import useArrivalState from './utils/useArrivalState';

function PublicOnly({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const { from, lastUserId } = useArrivalState<{ from: string; lastUserId: UserId | null }>();
  if (!user) return children;
  const mayReturn = lastUserId === null || lastUserId === user.userId;
  return from && mayReturn && roleOf(from) ? <Navigate to={from} replace /> : <StartPage />;
}

function RememberCheckIn() {
  const { code = '' } = useParams();
  const navigate = useNavigate();
  useEffect(() => {
    rememberCheckInCode(code);
    navigate('/bookings', { replace: true });
  }, [code, navigate]);
  return null;
}

function App() {
  return (
    <CrashCatcher>
      <AuthProvider>
        <Router>
          <Routes>
            <Route path="/login" element={<PublicOnly><Login /></PublicOnly>} />
            <Route path="/register" element={<PublicOnly><Register /></PublicOnly>} />
            <Route path="/forgot-password" element={<PublicOnly><ForgotPassword /></PublicOnly>} />
            <Route path="/reset-password" element={<ResetPassword />} />
            <Route path="/verify-email" element={<VerifyEmail />} />
            <Route path="/help" element={<Help />} />
            <Route element={<ProtectedRoute><Dashboard /></ProtectedRoute>}>
              <Route path="/home" />
              <Route path="/find" />
              <Route path="/bookings" />
              <Route path="/profile" />
              <Route path="/mentor/today" />
              <Route path="/mentor/schedule" />
              <Route path="/mentor/courses" />
              <Route path="/mentor/hours" />
              <Route path="/mentor/profile" />
              <Route path="/admin/mentors" />
              <Route path="/admin/courses" />
              <Route path="/admin/hours" />
              <Route path="/admin/reports" />
              <Route path="/admin/students" />
            </Route>
            <Route path="/dashboard" element={<ProtectedRoute><StartPage /></ProtectedRoute>} />
            <Route path="/check-in/:code" element={<RememberCheckIn />} />
            <Route path="*" element={<Navigate to="/dashboard" replace />} />
          </Routes>
        </Router>
      </AuthProvider>
    </CrashCatcher>
  );
}

export default App;
