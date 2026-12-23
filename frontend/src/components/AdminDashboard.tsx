import { useState } from 'react';
import type { ContactList } from '../utils/contactList';
import { PAGE_TITLE } from '../utils/styles';
import AdminMentorsPage from './AdminMentorsPage';
import AdminReportsTab from './AdminReportsTab';
import AdminStudentsTab from './AdminStudentsTab';
import CourseRequestsTab from './CourseRequestsTab';
import PageStack from './PageStack';
import SettleHoursTab from './SettleHoursTab';
import StudentsToContact from './StudentsToContact';
import SubjectsTab from './SubjectsTab';

function AdminDashboard() {
  const [toContact, setToContact] = useState<ContactList[]>([]);

  const handleContact = (list: ContactList) => {
    if (list.cancelledBookings.length > 0) setToContact((lists) => [...lists, list]);
  };

  return (
    <>
      {toContact.map((list) => (
        <StudentsToContact
          key={list.cancelledBookings[0]?.bookingId}
          list={list}
          onClose={() => setToContact((lists) => lists.filter((other) => other !== list))}
        />
      ))}
      <PageStack
        pages={[
          {
            address: '/admin/mentors',
            content: (onNotice) => <AdminMentorsPage onNotice={onNotice} onContact={handleContact} />
          },
          {
            address: '/admin/courses',
            content: (onNotice) => (
              <div className="space-y-6">
                <h1 className={PAGE_TITLE}>Courses</h1>
                <div className="grid lg:grid-cols-[3fr_2fr] gap-x-8 gap-y-10 items-start">
                  <CourseRequestsTab onNotice={onNotice} />
                  <SubjectsTab onNotice={onNotice} />
                </div>
              </div>
            )
          },
          { address: '/admin/hours', content: (onNotice) => <SettleHoursTab onNotice={onNotice} /> },
          { address: '/admin/reports', content: (onNotice) => <AdminReportsTab onNotice={onNotice} /> },
          { address: '/admin/students', content: (onNotice) => <AdminStudentsTab onNotice={onNotice} /> }
        ]}
      />
    </>
  );
}

export default AdminDashboard;
