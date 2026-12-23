import { useQuery } from '@tanstack/react-query';
import { KEYS, myAttendanceQuery } from '../api/queries.ts';
import type { AttendanceId, MyAttendanceResponse } from '../api/schemas.ts';
import useSave from '../api/useSave.ts';
import hoursService from '../services/hoursService';
import type { Notify } from '../utils/notice';
import { sessionTime } from '../utils/sessionTime';
import unreachable from '../utils/unreachable';
import withNotice from '../utils/withNotice';
import { CARD, PEACH_CARD, LINE_BUTTON, MAIN_BUTTON, SECTION_TITLE } from '../utils/styles';
import Loaded from './Loaded';

const answerState = ({ source, status, reason }: MyAttendanceResponse) => {
  switch (status) {
    case 'WAITING':
      return null;
    case 'CONFIRMED':
      return source === 'CHECK_IN' ? 'You checked in.' : 'You confirmed.';
    case 'DISPUTED':
      return "You said you weren't there. Waiting for review.";
    case 'ADMIN_CONFIRMED':
      return 'Confirmed after review.';
    case 'REJECTED':
      return `Rejected: ${reason}`;
    default:
      return unreachable(status);
  }
};

function HoursToConfirm({ onNotice, answered }: { onNotice: Notify; answered: boolean }) {
  const rows = useQuery(myAttendanceQuery);
  const confirm = useSave(hoursService.confirm, [KEYS.attendance]);
  const dispute = useSave(hoursService.dispute, [KEYS.attendance]);
  const saving = confirm.isPending || dispute.isPending;

  const handleConfirm = (attendanceId: AttendanceId) =>
    withNotice(onNotice, 'Failed to confirm your hours', async () => {
      await confirm.mutateAsync(attendanceId);
      return 'Thanks, your hours are confirmed.';
    });

  const handleDispute = (attendanceId: AttendanceId) =>
    withNotice(onNotice, 'Failed to send your answer', async () => {
      await dispute.mutateAsync(attendanceId);
      return "Thanks. We'll review these hours.";
    });

  if (answered && !rows.data) return null;

  return (
    <Loaded query={rows} what="your tutoring hours">
      {(loaded) => {
        const shown = loaded.filter(({ status }) => (status !== 'WAITING') === answered);
        return shown.length > 0 && (
          <section className="space-y-3.5">
            <h2 className={SECTION_TITLE}>{answered ? 'Your tutoring hours' : 'Needs your answer'}</h2>
            <ul className="space-y-3">
              {shown.map((row) => (
                <li
                  key={row.attendanceId}
                  className={`${row.status === 'WAITING' ? PEACH_CARD : CARD} space-y-1.5`}
                >
                  <p className="font-bold">{sessionTime(row)}</p>
                  <p>
                    {row.minutes === null
                      ? `You checked in to ${row.mentorName}'s drop-in.`
                      : `${row.mentorName} logged ${row.minutes} minutes with you.`}
                  </p>
                  {row.status === 'WAITING' ? (
                    <div className="flex flex-wrap items-center gap-2.5 pt-2">
                      <button
                        type="button"
                        disabled={saving}
                        onClick={() => handleConfirm(row.attendanceId)}
                        className={MAIN_BUTTON}
                      >
                        Confirm
                      </button>
                      <button
                        type="button"
                        disabled={saving}
                        onClick={() => handleDispute(row.attendanceId)}
                        className={LINE_BUTTON}
                      >
                        I wasn&apos;t there
                      </button>
                    </div>
                  ) : (
                    <p className={row.status === 'REJECTED' ? 'text-danger' : 'text-mauve'}>{answerState(row)}</p>
                  )}
                </li>
              ))}
            </ul>
          </section>
        );
      }}
    </Loaded>
  );
}

export default HoursToConfirm;
