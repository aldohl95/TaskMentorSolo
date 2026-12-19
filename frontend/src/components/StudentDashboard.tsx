import { useState } from 'react';
import type { Notice } from '../utils/notice';
import DashboardTabs from './DashboardTabs';
import FindMentorsTab from './FindMentorsTab';
import StudentBookingsTab from './StudentBookingsTab';
import StudentProfileTab from './StudentProfileTab';

type TabId = 'profile' | 'mentors' | 'bookings';

function StudentDashboard() {
  const [activeTab, setActiveTab] = useState<TabId>('profile');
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
      active={activeTab}
      notice={notice}
      onChange={openTab}
      tabs={[
        { id: 'profile', label: 'My Profile', content: <StudentProfileTab onNotice={setNotice} /> },
        { id: 'mentors', label: 'Find Mentors', content: <FindMentorsTab onBooked={handleBooked} /> },
        { id: 'bookings', label: 'My Bookings', content: <StudentBookingsTab onNotice={setNotice} /> }
      ]}
    />
  );
}

export default StudentDashboard;
