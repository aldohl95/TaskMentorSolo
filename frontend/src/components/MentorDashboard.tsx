import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import MentorHoursPage from './MentorHoursPage';
import MentorCoursesPage from './MentorCoursesPage';
import MentorProfilePage from './MentorProfilePage';
import MentorSchedule from './MentorSchedule';
import MentorToday from './MentorToday';
import PageStack, { type Arrival } from './PageStack';

function MentorDashboard({ arrival }: { arrival: Arrival }) {
  const navigate = useNavigate();
  const [adding, setAdding] = useState(false);
  return (
    <PageStack
      arrival={arrival}
      pages={[
        {
          address: '/mentor/today',
          content: () => (
            <MentorToday
              onAddTimes={() => {
                setAdding(true);
                navigate('/mentor/schedule');
              }}
            />
          )
        },
        {
          address: '/mentor/schedule',
          content: (onNotice) => <MentorSchedule adding={adding} onAdding={setAdding} onNotice={onNotice} />
        },
        { address: '/mentor/courses', content: (onNotice) => <MentorCoursesPage onNotice={onNotice} /> },
        { address: '/mentor/hours', content: (onNotice) => <MentorHoursPage onNotice={onNotice} /> },
        { address: '/mentor/profile', content: (onNotice) => <MentorProfilePage onNotice={onNotice} /> }
      ]}
    />
  );
}

export default MentorDashboard;
