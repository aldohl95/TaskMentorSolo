import { useState } from 'react';
import type { Notice } from '../utils/notice';
import ApprovedAvailability from './ApprovedAvailability';
import DashboardTabs from './DashboardTabs';
import MentorBookingsTab from './MentorBookingsTab';
import MentorProfileTab from './MentorProfileTab';
import MentorTasksTab from './MentorTasksTab';

type TabId = 'profile' | 'tasks' | 'availability' | 'bookings';

function MentorDashboard() {
  const [activeTab, setActiveTab] = useState<TabId>('profile');
  const [notice, setNotice] = useState<Notice>(null);

  const openTab = (id: TabId) => {
    setNotice(null);
    setActiveTab(id);
  };

  return (
    <DashboardTabs
      active={activeTab}
      notice={notice}
      onChange={openTab}
      tabs={[
        { id: 'profile', label: 'My Profile', content: <MentorProfileTab onNotice={setNotice} /> },
        { id: 'tasks', label: 'My Tasks', content: <MentorTasksTab onNotice={setNotice} /> },
        { id: 'availability', label: 'Availability', content: <ApprovedAvailability onNotice={setNotice} /> },
        { id: 'bookings', label: 'Bookings', content: <MentorBookingsTab /> }
      ]}
    />
  );
}

export default MentorDashboard;
