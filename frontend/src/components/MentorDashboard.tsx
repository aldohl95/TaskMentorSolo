import CoursesTab from './CoursesTab';
import ApprovedAvailability from './ApprovedAvailability';
import HoursTab from './HoursTab';
import MentorBookingsTab from './MentorBookingsTab';
import MentorProfilePage from './MentorProfilePage';
import MentorTasksTab from './MentorTasksTab';
import MentorToday from './MentorToday';
import PageStack, { type Arrival } from './PageStack';

function MentorDashboard({ arrival }: { arrival: Arrival }) {
  return (
    <PageStack
      arrival={arrival}
      pages={[
        { address: '/mentor/today', content: () => <MentorToday /> },
        {
          address: '/mentor/schedule',
          content: (onNotice) => (
            <div className="space-y-6">
              <ApprovedAvailability onNotice={onNotice} />
              <MentorBookingsTab />
            </div>
          )
        },
        {
          address: '/mentor/courses',
          content: (onNotice) => (
            <div className="space-y-6">
              <CoursesTab onNotice={onNotice} />
              <MentorTasksTab onNotice={onNotice} />
            </div>
          )
        },
        { address: '/mentor/hours', content: (onNotice) => <HoursTab onNotice={onNotice} /> },
        { address: '/mentor/profile', content: (onNotice) => <MentorProfilePage onNotice={onNotice} /> }
      ]}
    />
  );
}

export default MentorDashboard;
