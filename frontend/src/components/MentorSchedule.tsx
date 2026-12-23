import type { Notify } from '../utils/notice';
import { PAGE_TITLE } from '../utils/styles';
import ApprovedAvailability from './ApprovedAvailability';
import MentorBookingsTab from './MentorBookingsTab';

interface MentorScheduleProps {
  adding: boolean;
  onAdding: (adding: boolean) => void;
  onNotice: Notify;
}

function MentorSchedule({ onNotice }: MentorScheduleProps) {
  return (
    <div className="space-y-7">
      <h1 className={PAGE_TITLE}>Schedule</h1>
      <ApprovedAvailability onNotice={onNotice} />
      <MentorBookingsTab />
    </div>
  );
}

export default MentorSchedule;
