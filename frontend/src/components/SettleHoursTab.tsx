import { useQuery } from '@tanstack/react-query';
import { KEYS, toSettleQuery } from '../api/queries.ts';
import hoursService from '../services/hoursService';
import type { Notify } from '../utils/notice';
import { collegeIdOrNoId } from '../utils/collegeId';
import { sessionTime } from '../utils/sessionTime';
import Loaded from './Loaded';
import Review from './Review';
import { CARD, PAGE_TITLE } from '../utils/styles';

const AFFECTED = [KEYS.toSettle];
const decisionLabels = (reader: string) => ({
  approve: 'Confirm',
  refuse: 'Reject',
  send: 'Send rejection',
  reason: `Reason (${reader} will read this) *`
});

function SettleHoursTab({ onNotice }: { onNotice: Notify }) {
  const toSettle = useQuery(toSettleQuery);
  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>Hours to settle</h1>
      <p className="text-lg">If you reject, the tutor sees your reason. For a student’s hours, so does the student.</p>
      <Loaded query={toSettle} what="hours to settle">
        {({ rows, sessions }) =>
          rows.length === 0 && sessions.length === 0 ? (
            <p className="text-mauve">No hours are waiting for you.</p>
          ) : (
            <ul className="space-y-4">
              {rows.map((row) => (
                <li key={`row-${row.attendanceId}`} className={`${CARD} space-y-1`}>
                  <h2 className="text-lg font-bold break-words">
                    {row.studentName} ({collegeIdOrNoId(row.collegeId)})
                  </h2>
                  <p>{sessionTime(row)} with {row.mentorName}, {row.minutes} minutes logged</p>
                  <p className="font-semibold">
                    {row.status === 'DISPUTED'
                      ? `${row.studentName} said they weren’t there`
                      : 'No answer after 3 days'}
                  </p>
                  <Review
                    what="row"
                    approvedText="Confirmed."
                    refusedText="Rejected. The tutor and student will see your reason."
                    approve={() => hoursService.confirmRow(row.attendanceId)}
                    refuse={(reason) => hoursService.rejectRow(row.attendanceId, reason)}
                    onNotice={onNotice}
                    labels={decisionLabels('the tutor and student')}
                    affects={AFFECTED}
                  />
                </li>
              ))}
              {sessions.map((session) => (
                <li key={`session-${session.hourLogId}`} className={`${CARD} space-y-1`}>
                  <h2 className="text-lg font-bold break-words">
                    {session.dropIn
                      ? `Drop-in nobody checked into, ${session.walkIns === 1 ? '1 walk-in' : `${session.walkIns} walk-ins`}`
                      : 'Booked session where nobody was marked present'}
                  </h2>
                  <p>{sessionTime(session)} with {session.mentorName}, {session.minutes} minutes logged</p>
                  <Review
                    what="session"
                    approvedText="Confirmed."
                    refusedText="Rejected. The tutor will see your reason."
                    approve={() => hoursService.confirmSession(session.hourLogId)}
                    refuse={(reason) => hoursService.rejectSession(session.hourLogId, reason)}
                    onNotice={onNotice}
                    labels={decisionLabels('the tutor')}
                    affects={AFFECTED}
                  />
                </li>
              ))}
            </ul>
          )
        }
      </Loaded>
    </div>
  );
}

export default SettleHoursTab;
