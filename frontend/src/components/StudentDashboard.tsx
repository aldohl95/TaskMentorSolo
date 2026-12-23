import { useNavigate } from 'react-router-dom';
import { SESSION_BOOKED } from '../utils/notice';
import FindMentorsTab from './FindMentorsTab';
import PageStack, { type Arrival } from './PageStack';
import StudentBookingsTab from './StudentBookingsTab';
import StudentHome from './StudentHome';
import StudentProfilePage from './StudentProfilePage';

function StudentDashboard({ arrival }: { arrival: Arrival }) {
  const navigate = useNavigate();
  return (
    <PageStack
      arrival={arrival}
      pages={[
        { address: '/home', content: () => <StudentHome /> },
        {
          address: '/find',
          content: (onNotice) => (
            <FindMentorsTab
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
