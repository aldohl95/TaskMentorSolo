import { useState } from 'react';
import type { ContactList } from '../utils/contactList';
import { PAGE_TITLE } from '../utils/styles';
import AdminMentorsPage from './AdminMentorsPage';
import AdminReportsPage from './AdminReportsPage';
import AdminStudentsPage from './AdminStudentsPage';
import CourseRequests from './CourseRequests';
import PageStack from './PageStack';
import AdminHoursPage from './AdminHoursPage';
import StudentsToContact from './StudentsToContact';
import Subjects from './Subjects';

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
                  <CourseRequests onNotice={onNotice} />
                  <Subjects onNotice={onNotice} />
                </div>
              </div>
            )
          },
          { address: '/admin/hours', content: (onNotice) => <AdminHoursPage onNotice={onNotice} /> },
          { address: '/admin/reports', content: (onNotice) => <AdminReportsPage onNotice={onNotice} /> },
          { address: '/admin/students', content: (onNotice) => <AdminStudentsPage onNotice={onNotice} /> }
        ]}
      />
    </>
  );
}

export default AdminDashboard;
