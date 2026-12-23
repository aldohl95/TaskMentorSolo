import { useState } from 'react';
import type { ApprovalStatus } from '../api/schemas.ts';
import type { ContactList } from '../utils/contactList';
import type { Notice } from '../utils/notice';
import AdminMentorList from './AdminMentorList';
import AdminReportsTab from './AdminReportsTab';
import AdminStudentsTab from './AdminStudentsTab';
import CourseRequestsTab from './CourseRequestsTab';
import DashboardTabs from './DashboardTabs';
import SettleHoursTab from './SettleHoursTab';
import StudentsToContact from './StudentsToContact';
import SubjectsTab from './SubjectsTab';

type TabId = ApprovalStatus | 'COURSES' | 'SUBJECTS' | 'HOURS' | 'REPORTS' | 'STUDENTS';

function AdminDashboard() {
  const [activeTab, setActiveTab] = useState<TabId>('WAITING');
  const [notice, setNotice] = useState<Notice>(null);
  const [toContact, setToContact] = useState<ContactList[]>([]);

  const openTab = (id: TabId) => {
    setNotice(null);
    setActiveTab(id);
  };

  const handleContact = (list: ContactList) => {
    if (list.cancelledBookings.length > 0) setToContact((lists) => [...lists, list]);
  };

  const mentorsTab = (status: ApprovalStatus, label: string) => ({
    id: status,
    label,
    content: <AdminMentorList status={status} onNotice={setNotice} onContact={handleContact} />
  });

  return (
    <>
      {toContact.map((list) => (
        <StudentsToContact
          key={list.cancelledBookings[0]?.bookingId}
          list={list}
          onClose={() => setToContact((lists) => lists.filter((other) => other !== list))}
        />
      ))}
      <DashboardTabs<TabId>
        side="admin"
        active={activeTab}
        notice={notice}
        onChange={openTab}
        tabs={[
          mentorsTab('WAITING', 'Waiting'),
          { id: 'COURSES', label: 'Courses', content: <CourseRequestsTab onNotice={setNotice} /> },
          mentorsTab('APPROVED', 'Approved'),
          mentorsTab('REFUSED', 'Refused'),
          mentorsTab('REMOVED', 'Removed'),
          { id: 'SUBJECTS', label: 'Subjects', content: <SubjectsTab onNotice={setNotice} /> },
          { id: 'HOURS', label: 'Hours', content: <SettleHoursTab onNotice={setNotice} /> },
          { id: 'REPORTS', label: 'Reports', content: <AdminReportsTab onNotice={setNotice} /> },
          { id: 'STUDENTS', label: 'Students', content: <AdminStudentsTab onNotice={setNotice} /> }
        ]}
      />
    </>
  );
}

export default AdminDashboard;
