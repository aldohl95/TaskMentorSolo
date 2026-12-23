import { useState } from 'react';
import { KEYS } from '../api/queries.ts';
import type { BookingResponse, CourseTag, SlotResponse } from '../api/schemas.ts';
import useSave from '../api/useSave.ts';
import availabilityService from '../services/availabilityService';
import { placeOf } from '../utils/bookings';
import { campusDate, campusTimeRange } from '../utils/campusTime';
import { sessionEdges } from '../utils/clockTime';
import { courseNames } from '../utils/courseName';
import type { Notify } from '../utils/notice';
import { checkInCode, isPaused, studentAndTopic, studentsIn } from '../utils/sessions';
import { sessionTime } from '../utils/sessionTime';
import { CARD, DANGER_BUTTON, LINK, MAIN_BUTTON, QUIET_BUTTON, WARNING_NOTICE } from '../utils/styles';
import ChangeCourses from './ChangeCourses';
import ConfirmDialog from './ConfirmDialog';
import EndHours from './EndHours';
import MoveSessions from './MoveSessions';
import ShortenHours from './ShortenHours';

interface SessionDetailsProps {
  slot: SlotResponse;
  courses: CourseTag[];
  bookings: BookingResponse[] | undefined;
  onNotice: Notify;
}

function SessionDetails({ slot, courses, bookings, onNotice }: SessionDetailsProps) {
  const [panel, setPanel] = useState<'courses' | 'shorten' | 'move' | 'end' | null>(null);
  const [cancelling, setCancelling] = useState(false);
  const cancelSession = useSave(
    (reason: string) => availabilityService.cancelSession(slot.slotId, reason),
    [KEYS.slots, KEYS.bookings, KEYS.mentorProfile, KEYS.courses]
  );
  const open = slot.status === 'OPEN';
  const started = Date.now() >= Date.parse(slot.startsAt);
  const canChange = open && slot.capacity > 1 && (courses.length > 0 || slot.coursesOnly);
  const canShorten = open && sessionEdges(slot.weeklyHours).length > 2;
  const code = checkInCode(slot);
  const students = studentsIn(slot.slotId, bookings ?? []);
  const close = () => setPanel(null);

  return (
    <section aria-label="Session details" className={`${CARD} space-y-4 break-words`}>
      <div>
        <h3 className="text-2xl font-extrabold tracking-tight leading-tight">{campusDate(slot.startsAt)}</h3>
        <p className="text-lg font-semibold">{campusTimeRange(slot)}</p>
        <p>{placeOf(slot)}</p>
      </div>
      {open && slot.meetingLink && (
        <a href={slot.meetingLink} target="_blank" rel="noopener noreferrer" className={`${MAIN_BUTTON} w-full`}>
          Join meeting
        </a>
      )}
      {!open && <p className="font-semibold text-danger">Cancelled</p>}
      {open && !slot.dropIn && <p className="font-semibold">{slot.bookedCount} of {slot.capacity} booked</p>}
      {open && code && slot.checkInCode && (
        <div>
          <p className="font-semibold">Drop-in. Check-in code: {code}</p>
          <a href={`/check-in/${slot.checkInCode}`} className={`${LINK} break-all`}>
            {`${window.location.origin}/check-in/${slot.checkInCode}`}
          </a>
        </div>
      )}
      {open && slot.coursesOnly && (
        <p className={isPaused(slot) ? WARNING_NOTICE : 'text-mauve'}>
          {isPaused(slot)
            ? `No courses listed, so students can’t ${slot.dropIn ? 'check in' : 'book this'}`
            : `Only ${courseNames(slot.courses)}`}
        </p>
      )}
      {students.map((booking) => (
        <div key={booking.bookingId} className="border-t border-line pt-4 space-y-1">
          <p className="font-bold">{studentAndTopic(booking)}</p>
          {booking.student.major && <p className="text-mauve">Major: {booking.student.major}</p>}
          {booking.studentMsg && <p className="whitespace-pre-wrap">“{booking.studentMsg}”</p>}
          {booking.studentEmail && (
            <a href={`mailto:${booking.studentEmail}`} className={`${LINK} break-all`}>{booking.studentEmail}</a>
          )}
        </div>
      ))}
      {open && !slot.dropIn && slot.bookedCount === 0 && <p className="text-mauve">Nobody has booked this yet.</p>}
      {open && panel === null && (
        <div className="flex flex-col gap-2">
          {!started && (
            <>
              {canChange && (
                <button type="button" onClick={() => setPanel('courses')} className={QUIET_BUTTON}>Change courses</button>
              )}
              {canShorten && (
                <button type="button" onClick={() => setPanel('shorten')} className={QUIET_BUTTON}>Shorten hours</button>
              )}
              <button type="button" onClick={() => setPanel('move')} className={QUIET_BUTTON}>Move</button>
              <button type="button" onClick={() => setPanel('end')} className={DANGER_BUTTON}>End these hours from here</button>
            </>
          )}
          <button type="button" onClick={() => setCancelling(true)} className={DANGER_BUTTON}>Cancel session</button>
        </div>
      )}
      {canChange && panel === 'courses' && (
        <ChangeCourses slot={slot} courses={courses} onNotice={onNotice} onClose={close} />
      )}
      {open && panel === 'shorten' && <ShortenHours slot={slot} onNotice={onNotice} onClose={close} />}
      {open && panel === 'move' && <MoveSessions slot={slot} onNotice={onNotice} onClose={close} />}
      {open && panel === 'end' && <EndHours slot={slot} onNotice={onNotice} onClose={close} />}
      {cancelling && (
        <ConfirmDialog
          title="Cancel this session?"
          text={`${sessionTime(slot)}. Anyone who booked it is emailed your reason.`}
          reason={{ label: 'Reason (your students will read this) *', required: true }}
          confirm="Cancel session"
          keep="Keep session"
          failure="Failed to cancel the session"
          onConfirm={async (reason) => {
            await cancelSession.mutateAsync(reason);
            return 'Session cancelled. Its bookings were cancelled too.';
          }}
          onNotice={onNotice}
          onClose={() => setCancelling(false)}
        />
      )}
    </section>
  );
}

export default SessionDetails;
