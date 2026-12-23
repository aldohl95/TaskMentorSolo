import { useState } from 'react';
import useAuth from '../auth/useAuth';
import type { Notice } from '../utils/notice';
import { pendingCheckInCode } from '../utils/pendingCheckIn';
import ApplyToMentor from './ApplyToMentor';
import DashboardTabs from './DashboardTabs';
import FindMentorsTab from './FindMentorsTab';
import StudentBookingsTab from './StudentBookingsTab';
import StudentProfileTab from './StudentProfileTab';

type TabId = 'profile' | 'mentors' | 'bookings' | 'apply';

function StudentDashboard({ onApplied }: { onApplied: () => void }) {
  const { user } = useAuth();
  const canApply = user !== null && !user.roles.includes('MENTOR');
  const [activeTab, setActiveTab] = useState<TabId>(() => (pendingCheckInCode() ? 'bookings' : 'profile'));
  const [notice, setNotice] = useState<Notice>(null);

  const openTab = (id: TabId) => {
    setNotice(null);
    setActiveTab(id);
  };

  const handleBooked = () => {
    setNotice({ kind: 'success', text: 'Session booked!' });
    setActiveTab('bookings');
  };

  return (
    <DashboardTabs
      side="student"
      active={activeTab}
      notice={notice}
      onChange={openTab}
      tabs={[
        { id: 'profile', label: 'My Profile', content: <StudentProfileTab onNotice={setNotice} /> },
        { id: 'mentors', label: 'Find Mentors', content: <FindMentorsTab onBooked={handleBooked} /> },
        { id: 'bookings', label: 'My Bookings', content: <StudentBookingsTab onNotice={setNotice} /> },
        ...(canApply
          ? [{ id: 'apply' as const, label: 'Become a Tutor', content: <ApplyToMentor onNotice={setNotice} onApplied={onApplied} /> }]
          : [])
      ]}
    />
  );
}

export default StudentDashboard;
