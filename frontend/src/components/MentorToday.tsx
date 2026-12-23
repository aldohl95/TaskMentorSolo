import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { loggableHoursQuery, mentorBookingsQuery, mentorProfileQuery, mySlotsQuery } from '../api/queries.ts';
import type { BookingResponse, SlotResponse } from '../api/schemas.ts';
import { count } from '../utils/bookingOutcome';
import { placeOf } from '../utils/bookings';
import { campusDayOf, campusTimeRange, whenInWords } from '../utils/campusTime';
import { checkInCode, checkInStillOpen, dropInName, isRunning, someoneComes, studentAndTopic, studentsIn } from '../utils/sessions';
import { CARD, MAIN_BUTTON, PAGE_TITLE, PEACH_BUTTON, QUIET_BUTTON, SECTION_TITLE } from '../utils/styles';
import useNow from '../utils/useNow';
import ApprovalBanner from './ApprovalBanner';
import Loaded from './Loaded';
import NextSession from './NextSession';

const PAUSED = 'No courses listed, so students can’t check in';

function NextForMentor({ slot, bookings }: { slot: SlotResponse; bookings: BookingResponse[] }) {
  const coming = studentsIn(slot.slotId, bookings);
  const [only] = coming;
  const code = checkInCode(slot);
  if (slot.dropIn) {
    return (
      <NextSession
        session={slot}
        who={dropInName(slot)}
        note={code ? <p className="mt-3 text-xl font-bold">Check-in code: {code}</p> : <p className="mt-3">{PAUSED}</p>}
      />
    );
  }
  if (coming.length !== 1 || !only) {
    return (
      <NextSession
        session={slot}
        who={`${slot.bookedCount} of ${slot.capacity} booked`}
        note={
          <ul className="mt-3 space-y-0.5">
            {coming.map((booking) => (
              <li key={booking.bookingId}>{studentAndTopic(booking)}</li>
            ))}
          </ul>
        }
      />
    );
  }
  return (
    <NextSession
      session={slot}
      who={studentAndTopic(only)}
      note={only.studentMsg && <p className="mt-3 whitespace-pre-wrap break-words">“{only.studentMsg}”</p>}
    >
      {only.studentEmail && (
        <a href={`mailto:${only.studentEmail}`} className={PEACH_BUTTON}>Email {only.student.firstName}</a>
      )}
    </NextSession>
  );
}

const stateOf = (slot: SlotResponse, now: number) => {
  if (checkInStillOpen(slot, now)) return 'drop-in, check-in still open';
  if (slot.dropIn) return 'drop-in';
  return slot.bookedCount > 0 ? 'booked' : 'open';
};

function AlsoToday({ slots, bookings, now }: { slots: SlotResponse[]; bookings: BookingResponse[]; now: number }) {
  if (slots.length === 0) return null;
  return (
    <section aria-labelledby="also-today" className="space-y-3.5">
      <h2 id="also-today" className={SECTION_TITLE}>Also today</h2>
      <ul className={`${CARD} py-2!`}>
        {slots.map((slot) => (
          <li
            key={slot.slotId}
            className="py-4 border-t border-line first:border-t-0 flex flex-wrap items-center justify-between gap-x-6 gap-y-2"
          >
            <div className="min-w-0">
              <p className="font-bold">{campusTimeRange(slot)}, {stateOf(slot, now)}</p>
              <p className="text-mauve">
                {[placeOf(slot), ...studentsIn(slot.slotId, bookings).map(studentAndTopic)].join('. ')}
              </p>
            </div>
            {slot.meetingLink && (
              <a href={slot.meetingLink} target="_blank" rel="noopener noreferrer" className={QUIET_BUTTON}>
                Join meeting
              </a>
            )}
            {checkInCode(slot) && (
              <p>
                Check-in code <span className="block text-2xl font-bold tracking-wide">{checkInCode(slot)}</span>
              </p>
            )}
          </li>
        ))}
      </ul>
    </section>
  );
}

interface DayProps {
  slots: SlotResponse[];
  bookings: BookingResponse[];
  onAddTimes: () => void;
}

function Day({ slots, bookings, onAddTimes }: DayProps) {
  const now = useNow();
  const running = slots.filter((slot) => isRunning(slot, now));
  const today = running.filter(({ startsAt }) => startsAt.slice(0, 10) === campusDayOf(now, startsAt));
  const next = running.find(someoneComes);
  const comingToday = today.filter(someoneComes).length;
  const rest = [...slots.filter((slot) => checkInStillOpen(slot, now)), ...today.filter((slot) => slot !== next)];

  return (
    <>
      {next ? (
        <>
          <h1 className={PAGE_TITLE}>
            {comingToday > 0
              ? `${count(comingToday, 'session')} today`
              : `Your next session is ${whenInWords(next.startsAt, now)}`}
          </h1>
          <NextForMentor slot={next} bookings={bookings} />
        </>
      ) : (
        <>
          <h1 className={PAGE_TITLE}>No sessions coming up</h1>
          <p className="text-lg">
            {running.length > 0
              ? 'You have open times, but nobody has booked them yet.'
              : 'Add the times you’re free, so students can book you.'}
          </p>
          <button type="button" onClick={onAddTimes} className={MAIN_BUTTON}>Add open times</button>
        </>
      )}
      <AlsoToday slots={rest} bookings={bookings} now={now} />
    </>
  );
}

function ToLog() {
  const sessions = useQuery(loggableHoursQuery);
  return (
    <Loaded query={sessions} what="your sessions to log">
      {(loaded) => {
        const waiting = loaded.filter(({ open, log }) => open && log === null).length;
        return waiting > 0 && (
          <section className={`${CARD} bg-peach-soft! flex flex-wrap items-center justify-between gap-4`}>
            <div>
              <h2 className="text-lg font-bold">{count(waiting, 'session')} to log</h2>
              <p>Log each tutoring session within 7 days of its end.</p>
            </div>
            <Link to="/mentor/hours" className={MAIN_BUTTON}>Log hours</Link>
          </section>
        );
      }}
    </Loaded>
  );
}

function ApprovedDay({ onAddTimes }: { onAddTimes: () => void }) {
  const slots = useQuery(mySlotsQuery);
  const bookings = useQuery(mentorBookingsQuery);
  return (
    <Loaded query={slots} what="your sessions">
      {(loaded) => (
        <Loaded query={bookings} what="your bookings">
          {(booked) => <Day slots={loaded} bookings={booked} onAddTimes={onAddTimes} />}
        </Loaded>
      )}
    </Loaded>
  );
}

function MentorToday({ onAddTimes }: { onAddTimes: () => void }) {
  const profile = useQuery(mentorProfileQuery);
  return (
    <div className="space-y-7">
      <Loaded query={profile} what="your profile">
        {(data) =>
          data?.approvalStatus === 'APPROVED' ? (
            <ApprovedDay onAddTimes={onAddTimes} />
          ) : (
            <>
              <h1 className={PAGE_TITLE}>Welcome</h1>
              <ApprovalBanner profile={data} />
              <Link to="/mentor/profile" className={MAIN_BUTTON}>Open your profile</Link>
            </>
          )
        }
      </Loaded>
      <ToLog />
    </div>
  );
}

export default MentorToday;
