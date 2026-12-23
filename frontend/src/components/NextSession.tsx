import type { ReactNode } from 'react';
import type { BookingResponse } from '../api/schemas.ts';
import { placeOf } from '../utils/bookings';
import { campusClockTime, campusShortDate } from '../utils/campusTime';
import { PEACH_BUTTON } from '../utils/styles';

interface NextSessionProps {
  session: Pick<BookingResponse, 'startsAt' | 'endsAt' | 'mode' | 'building' | 'room' | 'meetingLink'>;
  who: string;
  note?: ReactNode;
  children?: ReactNode;
}

function NextSession({ session, who, note, children }: NextSessionProps) {
  return (
    <section
      aria-label="Next session"
      className="bg-plum text-white rounded-[1.75rem] p-6 sm:p-9 lg:p-11 flex flex-wrap items-end gap-x-12 gap-y-7"
    >
      <div className="flex-1 basis-80 min-w-0">
        <p className="text-lg font-semibold">{campusShortDate(session.startsAt)}</p>
        <p className="mt-1.5 text-5xl sm:text-7xl lg:text-[5.25rem] font-extrabold tracking-tighter leading-none">
          {campusClockTime(session.startsAt)}
        </p>
        <p className="mt-5 text-xl font-semibold break-words">{who}</p>
        <p className="mt-0.5 text-lg">{placeOf(session)}, until {campusClockTime(session.endsAt)}</p>
        {note}
      </div>
      <div className="flex flex-col items-start gap-3">
        {session.meetingLink && (
          <a href={session.meetingLink} target="_blank" rel="noopener noreferrer" className={PEACH_BUTTON}>
            Join meeting
          </a>
        )}
        {children}
      </div>
    </section>
  );
}

export default NextSession;
