import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import type { SubjectId } from '../api/schemas.ts';
import { SESSION_BOOKED } from '../utils/notice';
import FindMentorsTab from './FindMentorsTab';
import PageStack, { type Arrival } from './PageStack';
import StudentBookingsTab from './StudentBookingsTab';
import StudentHome from './StudentHome';
import StudentProfilePage from './StudentProfilePage';

function StudentDashboard({ arrival }: { arrival: Arrival }) {
  const navigate = useNavigate();
  const [subjectId, setSubjectId] = useState<SubjectId | null>(null);
  const [freshSearch, setFreshSearch] = useState(0);
  return (
    <PageStack
      arrival={arrival}
      pages={[
        {
          address: '/home',
          content: (onNotice) => (
            <StudentHome
              onNotice={onNotice}
              onSubject={(chosen) => {
                setSubjectId(chosen);
                setFreshSearch(freshSearch + 1);
                navigate('/find');
              }}
            />
          )
        },
        {
          address: '/find',
          content: (onNotice) => (
            <FindMentorsTab
              key={freshSearch}
              subjectId={subjectId}
              onSubject={setSubjectId}
              onBooked={() => {
                onNotice(SESSION_BOOKED, '/bookings');
                navigate('/bookings');
              }}
            />
          )
        },
        { address: '/bookings', content: (onNotice) => <StudentBookingsTab onNotice={onNotice} /> },
        { address: '/profile', content: (onNotice) => <StudentProfilePage onNotice={onNotice} /> }
      ]}
    />
  );
}

export default StudentDashboard;
