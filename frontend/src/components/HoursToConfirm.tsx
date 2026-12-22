import { useQuery } from '@tanstack/react-query';
import { KEYS, myAttendanceQuery } from '../api/queries.ts';
import type { AttendanceId, MyAttendanceResponse } from '../api/schemas.ts';
import useSave from '../api/useSave.ts';
import hoursService from '../services/hoursService';
import type { Notify } from '../utils/notice';
import { sessionTime } from '../utils/sessionTime';
import unreachable from '../utils/unreachable';
import withNotice from '../utils/withNotice';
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

function HoursToConfirm({ onNotice }: { onNotice: Notify }) {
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

  return (
    <Loaded query={rows} what="your tutoring hours">
      {(loaded) => loaded.length > 0 && (
    <section className="mb-6">
      <h3 className="text-lg font-semibold mb-2">Your tutoring hours</h3>
      <ul className="space-y-3">
        {loaded.map((row) => (
          <li key={row.attendanceId} className="border rounded-lg p-4 space-y-1 text-sm text-gray-700">
            <p className="font-semibold text-gray-900">{sessionTime(row)}</p>
            <p>
              {row.minutes === null
                ? `You checked in to ${row.mentorName}'s drop-in.`
                : `${row.mentorName} logged ${row.minutes} minutes with you.`}
            </p>
            {row.status === 'WAITING' ? (
              <div className="flex gap-2 pt-1">
                <button
                  type="button"
                  disabled={saving}
                  onClick={() => handleConfirm(row.attendanceId)}
                  className="px-3 py-1 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
                >
                  Confirm
                </button>
                <button
                  type="button"
                  disabled={saving}
                  onClick={() => handleDispute(row.attendanceId)}
                  className="px-3 py-1 border border-red-300 text-red-700 rounded-md hover:bg-red-50 disabled:opacity-50"
                >
                  I wasn&apos;t there
                </button>
              </div>
            ) : (
              <p className={row.status === 'REJECTED' ? 'text-red-700' : 'text-gray-600'}>{answerState(row)}</p>
            )}
          </li>
        ))}
      </ul>
    </section>
      )}
    </Loaded>
  );
}

export default HoursToConfirm;
