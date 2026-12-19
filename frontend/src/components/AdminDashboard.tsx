import { useState } from 'react';
import type { Notice } from '../utils/notice';
import AdminMentorList from './AdminMentorList';
import DashboardTabs from './DashboardTabs';

type TabId = 'waiting' | 'approved' | 'refused';

function AdminDashboard() {
  const [activeTab, setActiveTab] = useState<TabId>('waiting');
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
        { id: 'waiting', label: 'Waiting', content: <AdminMentorList status="WAITING" onNotice={setNotice} /> },
        { id: 'approved', label: 'Approved', content: <AdminMentorList status="APPROVED" onNotice={setNotice} /> },
        { id: 'refused', label: 'Refused', content: <AdminMentorList status="REFUSED" onNotice={setNotice} /> }
      ]}
    />
  );
}

export default AdminDashboard;
