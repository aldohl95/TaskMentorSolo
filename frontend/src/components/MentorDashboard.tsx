import { useState } from 'react';
import type { Notice } from '../utils/notice';
import ApprovedAvailability from './ApprovedAvailability';
import CoursesTab from './CoursesTab';
import DashboardTabs from './DashboardTabs';
import HoursTab from './HoursTab';
import MentorBookingsTab from './MentorBookingsTab';
import MentorProfileTab from './MentorProfileTab';
import MentorTasksTab from './MentorTasksTab';

type TabId = 'profile' | 'courses' | 'tasks' | 'availability' | 'bookings' | 'hours';

function MentorDashboard() {
  const [activeTab, setActiveTab] = useState<TabId>('profile');
  const [notice, setNotice] = useState<Notice>(null);

  const openTab = (id: TabId) => {
    setNotice(null);
    setActiveTab(id);
  };

  return (
    <DashboardTabs
      side="mentor"
      active={activeTab}
      notice={notice}
      onChange={openTab}
      tabs={[
        { id: 'profile', label: 'My Profile', content: <MentorProfileTab onNotice={setNotice} /> },
        { id: 'courses', label: 'Courses', content: <CoursesTab onNotice={setNotice} /> },
        { id: 'tasks', label: 'My Tasks', content: <MentorTasksTab onNotice={setNotice} /> },
        { id: 'availability', label: 'Availability', content: <ApprovedAvailability onNotice={setNotice} /> },
        { id: 'bookings', label: 'Bookings', content: <MentorBookingsTab /> },
        { id: 'hours', label: 'Hours', content: <HoursTab onNotice={setNotice} /> }
      ]}
    />
  );
}

export default MentorDashboard;
