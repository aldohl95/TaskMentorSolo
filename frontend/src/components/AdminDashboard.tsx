import { useState } from 'react';
import type { ApprovalStatus, RemovedMentorResponse } from '../api/schemas.ts';
import type { Notice } from '../utils/notice';
import AdminMentorList from './AdminMentorList';
import DashboardTabs from './DashboardTabs';
import StudentsToContact from './StudentsToContact';

const TABS: { id: ApprovalStatus; label: string }[] = [
  { id: 'WAITING', label: 'Waiting' },
  { id: 'APPROVED', label: 'Approved' },
  { id: 'REFUSED', label: 'Refused' },
  { id: 'REMOVED', label: 'Removed' }
];

function AdminDashboard() {
  const [activeTab, setActiveTab] = useState<ApprovalStatus>('WAITING');
  const [notice, setNotice] = useState<Notice>(null);
  const [toContact, setToContact] = useState<RemovedMentorResponse[]>([]);

  const openTab = (id: ApprovalStatus) => {
    setNotice(null);
    setActiveTab(id);
  };

  const handleRemoved = (removed: RemovedMentorResponse) => {
    if (removed.cancelledBookings.length > 0) setToContact((lists) => [...lists, removed]);
  };

  return (
    <>
      {toContact.map((removed) => (
        <StudentsToContact
          key={removed.cancelledBookings[0]?.bookingId}
          removed={removed}
          onClose={() => setToContact((lists) => lists.filter((list) => list !== removed))}
        />
      ))}
      <DashboardTabs
        active={activeTab}
        notice={notice}
        onChange={openTab}
        tabs={TABS.map(({ id, label }) => ({
          id,
          label,
          content: <AdminMentorList status={id} onNotice={setNotice} onRemoved={handleRemoved} />
        }))}
      />
    </>
  );
}

export default AdminDashboard;
