import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { studentBookingsQuery, studentProfileQuery, tutoredSubjectsQuery } from '../api/queries.ts';
import type { BookingResponse, SubjectId } from '../api/schemas.ts';
import { canStillCancel, nextBooking } from '../utils/bookings';
import { cancelMoment, whenInWords } from '../utils/campusTime';
import type { Notify } from '../utils/notice';
import { CHIP, MAIN_BUTTON, PAGE_TITLE, PEACH_BUTTON, SECTION_TITLE, WARNING_NOTICE } from '../utils/styles';
import useNow from '../utils/useNow';
import HoursToConfirm from './HoursToConfirm';
import Loaded from './Loaded';
import NextSession from './NextSession';

const heading = (next: BookingResponse, now: number) =>
  Date.parse(next.startsAt) <= now ? 'Your session is on now' : `Your next session is ${whenInWords(next.startsAt, now)}`;

function Upcoming({ bookings }: { bookings: BookingResponse[] }) {
  const now = useNow();
  const next = nextBooking(bookings, now);
  if (!next) {
    return (
      <>
        <h1 className={PAGE_TITLE}>Nothing booked yet</h1>
        <p className="text-lg">Find someone to help with a course, your resume or your next step.</p>
        <Link to="/find" className={MAIN_BUTTON}>Find a tutor</Link>
      </>
    );
  }
  const { mentor, task } = next;
  return (
    <>
      <h1 className={PAGE_TITLE}>{heading(next, now)}</h1>
      <NextSession session={next} who={`${mentor.firstName} ${mentor.lastName}${task ? `, ${task.title}` : ''}`}>
        <Link to="/bookings" className={next.meetingLink ? 'font-semibold underline underline-offset-2' : PEACH_BUTTON}>
          See details
        </Link>
        {canStillCancel(next, now) && <p className="text-[0.9375rem]">You can cancel until {cancelMoment(next)}</p>}
      </NextSession>
    </>
  );
}

function StudentHome({ onSubject, onNotice }: { onSubject: (id: SubjectId) => void; onNotice: Notify }) {
  const bookings = useQuery(studentBookingsQuery);
  const profile = useQuery(studentProfileQuery);
  const subjects = useQuery(tutoredSubjectsQuery);
  return (
    <div className="space-y-7">
      {profile.data === null && (
        <div className={WARNING_NOTICE}>
          <Link to="/profile" className="font-semibold underline underline-offset-2">Fill in your profile</Link> first, so
          you can book a session.
        </div>
      )}
      <Loaded query={bookings} what="your bookings">
        {(loaded) => <Upcoming bookings={loaded} />}
      </Loaded>
      <div className="grid lg:grid-cols-2 gap-x-10 gap-y-8 items-start">
        <Loaded query={subjects} what="subjects">
          {(loaded) => loaded.length > 0 && (
            <section className="space-y-3.5">
              <h2 className={SECTION_TITLE}>Get help with</h2>
              <div className="flex flex-wrap gap-2.5">
                {loaded.map(({ subjectId, name }) => (
                  <button key={subjectId} type="button" onClick={() => onSubject(subjectId)} className={CHIP}>
                    {name}
                  </button>
                ))}
              </div>
            </section>
          )}
        </Loaded>
        <HoursToConfirm answered={false} onNotice={onNotice} />
      </div>
    </div>
  );
}

export default StudentHome;
