import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { loggableHoursQuery, myHoursReportQuery } from '../api/queries.ts';
import type { HourLogResponse, LoggableSessionResponse, ReportRange } from '../api/schemas.ts';
import { campusDate } from '../utils/campusTime';
import type { Notify } from '../utils/notice';
import { sessionTime } from '../utils/sessionTime';
import unreachable from '../utils/unreachable';
import reportService from '../services/reportService';
import HoursReport from './HoursReport';
import Loaded from './Loaded';
import LogHoursForm from './LogHoursForm';
import { CARD, PEACH_CARD, PAGE_TITLE, QUIET_BUTTON, SECTION_TITLE } from '../utils/styles';

type Attendee = HourLogResponse['attendees'][number];
type Change = HourLogResponse['changes'][number];

const attendeeState = ({ source, status, reason }: Attendee) => {
  switch (status) {
    case 'WAITING':
      return 'waiting for them to confirm';
    case 'CONFIRMED':
      return source === 'CHECK_IN' ? 'checked in' : 'confirmed';
    case 'DISPUTED':
      return "said they weren't there";
    case 'ADMIN_CONFIRMED':
      return 'confirmed by an admin';
    case 'REJECTED':
      return `rejected: ${reason}`;
    default:
      return unreachable(status);
  }
};

const describeChange = ({ kind, studentName, oldValue, newValue }: Change) => {
  switch (kind) {
    case 'LOGGED':
      return `Logged ${newValue} minutes`;
    case 'MINUTES':
      return `Minutes changed from ${oldValue} to ${newValue}`;
    case 'WALK_INS':
      return `Walk-ins changed from ${oldValue ?? 0} to ${newValue}`;
    case 'ADDED':
      return `Marked ${studentName} present`;
    case 'REMOVED':
      return `Removed ${studentName}`;
    case 'CONFIRMED':
      return `${studentName} confirmed`;
    case 'DISPUTED':
      return `${studentName} said they weren't there`;
    case 'ADMIN_CONFIRMED':
      return studentName ? `An admin confirmed ${studentName}` : 'An admin confirmed the session';
    case 'REJECTED':
      return studentName ? `An admin rejected ${studentName}` : 'An admin rejected the session';
    default:
      return unreachable(kind);
  }
};

function LogSummary({ log, dropIn }: { log: HourLogResponse; dropIn: boolean }) {
  return (
    <div className="space-y-1">
      <p className="font-semibold">Logged {log.minutes} minutes</p>
      {dropIn && <p>{log.walkIns === 1 ? '1 walk-in' : `${log.walkIns} walk-ins`} who didn&apos;t check in</p>}
      {log.attendees.length > 0 ? (
        <ul className="list-disc pl-5">
          {log.attendees.map((attendee) => (
            <li key={attendee.attendanceId}>{attendee.studentName}: {attendeeState(attendee)}</li>
          ))}
        </ul>
      ) : (
        log.status === 'LOGGED' && <p>Nobody came, so an admin will check this session.</p>
      )}
      {log.status === 'REJECTED' && <p className="text-danger">Rejected: {log.reason}</p>}
      {log.status === 'ADMIN_CONFIRMED' && <p>Confirmed by an admin</p>}
      <details>
        <summary className="font-semibold text-plum">History</summary>
        <ul className="list-disc pl-5">
          {log.changes.map((change, index) => (
            <li key={index}>{campusDate(change.changedAt)}: {describeChange(change)}</li>
          ))}
        </ul>
      </details>
    </div>
  );
}

function SessionToLog({ session, onNotice }: { session: LoggableSessionResponse; onNotice: Notify }) {
  const [changing, setChanging] = useState(false);
  const { log } = session;
  return (
    <li className={`${log === null && session.open ? PEACH_CARD : CARD} space-y-2 break-words`}>
      <h3 className="text-lg font-bold">{sessionTime(session)}</h3>
      <p>{session.dropIn ? 'Drop-in' : `Booked by ${session.students.map((student) => student.studentName).join(', ')}`}</p>
      <p className="text-mauve">
        {session.open
          ? `You can log or change this until ${campusDate(session.logClosesAt)}.`
          : `Logging closed on ${campusDate(session.logClosesAt)}.`}
      </p>
      {log === null || changing ? (
        <LogHoursForm
          key={log?.hourLogId ?? 'new'}
          session={session}
          onNotice={onNotice}
          onDone={() => setChanging(false)}
          onCancel={log === null ? undefined : () => setChanging(false)}
        />
      ) : (
        <>
          <LogSummary log={log} dropIn={session.dropIn} />
          {log.status === 'LOGGED' && session.open && (
            <button
              type="button"
              onClick={() => setChanging(true)}
              className={QUIET_BUTTON}
            >
              Change log
            </button>
          )}
        </>
      )}
    </li>
  );
}

function MentorHoursPage({ onNotice }: { onNotice: Notify }) {
  const sessions = useQuery(loggableHoursQuery);
  const [range, setRange] = useState<ReportRange | null>(null);
  const report = useQuery(myHoursReportQuery(range));
  return (
    <div className="space-y-9">
      <h1 className={PAGE_TITLE}>Hours</h1>
      <section className="space-y-3.5">
        <div>
          <h2 className={SECTION_TITLE}>Sessions to log</h2>
          <p className="text-mauve">Log each tutoring session within 7 days of its end.</p>
        </div>
        <Loaded query={sessions} what="your sessions to log">
          {(loaded) =>
            loaded.length === 0 ? (
              <p>No tutoring sessions from the last 7 days to log.</p>
            ) : (
              <ul className="space-y-4">
                {loaded.map((session) => (
                  <SessionToLog key={session.slotId} session={session} onNotice={onNotice} />
                ))}
              </ul>
            )
          }
        </Loaded>
      </section>
      <section className="space-y-3.5">
        <h2 className={SECTION_TITLE}>Report</h2>
        <HoursReport
          what="your report"
          withTutor={false}
          report={report}
          range={range}
          onRangeChange={setRange}
          csv={reportService.mineCsv}
          onNotice={onNotice}
        />
      </section>
    </div>
  );
}

export default MentorHoursPage;
