import { useState } from 'react';
import type { BookingResponse, CourseTag, SlotId, SlotResponse } from '../api/schemas.ts';
import { browserDay, campusDayOf, weekLabel } from '../utils/campusTime';
import type { Notify } from '../utils/notice';
import { SESSION_COLORS } from '../utils/sessions';
import { MAIN_BUTTON, PAGE_TITLE, WHITE_BUTTON } from '../utils/styles';
import useNow from '../utils/useNow';
import useWide from '../utils/useWide';
import { layWeek, mondayOf, shiftDays } from '../utils/week';
import SessionDetails from './SessionDetails';
import WeekCalendar from './WeekCalendar';
import WeekList from './WeekList';

const KEY = [
  { label: 'Booked', colors: SESSION_COLORS.booked },
  { label: 'Open', colors: SESSION_COLORS.open },
  { label: 'Drop-in', colors: SESSION_COLORS.dropIn }
];

interface MentorWeekProps {
  slots: SlotResponse[];
  courses: CourseTag[];
  bookings: BookingResponse[] | undefined;
  onAdd: () => void;
  onNotice: Notify;
}

function MentorWeek({ slots, courses, bookings, onAdd, onNotice }: MentorWeekProps) {
  const now = useNow();
  const wide = useWide();
  const [chosenWeek, setChosenWeek] = useState<string | null>(null);
  const [chosen, setChosen] = useState<SlotId | null>(null);
  const [first] = slots;
  const today = first ? campusDayOf(now, first.startsAt) : browserDay(now);
  const thisWeek = mondayOf(today);
  const monday = chosenWeek ?? (first && first.startsAt.slice(0, 10) > today ? mondayOf(first.startsAt.slice(0, 10)) : thisWeek);
  const week = layWeek(slots, monday);
  const inWeek = week.days.flatMap(({ sessions }) => sessions.map(({ session }) => session));
  const selected =
    inWeek.find(({ slotId }) => slotId === chosen) ?? inWeek.find(({ status }) => status === 'OPEN') ?? inWeek[0];
  const view = { week, bookings: bookings ?? [], selected: selected?.slotId ?? null, onSelect: setChosen };
  const details = selected && (
    <SessionDetails key={selected.slotId} slot={selected} courses={courses} bookings={bookings} onNotice={onNotice} />
  );
  const quiet = WHITE_BUTTON;

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <h1 className={PAGE_TITLE}>{weekLabel(monday, week.days.at(-1)?.date ?? monday)}</h1>
        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            aria-label="Previous week"
            disabled={monday <= thisWeek}
            onClick={() => setChosenWeek(shiftDays(monday, -7))}
            className={quiet}
          >
            ←
          </button>
          <button type="button" onClick={() => setChosenWeek(thisWeek)} className={quiet}>This week</button>
          <button type="button" aria-label="Next week" onClick={() => setChosenWeek(shiftDays(monday, 7))} className={quiet}>
            →
          </button>
          <button type="button" onClick={onAdd} className={MAIN_BUTTON}>Add open times</button>
        </div>
      </div>
      <ul className="flex flex-wrap gap-x-5 gap-y-1.5 text-[0.9375rem]">
        {KEY.map(({ label, colors }) => (
          <li key={label} className="flex items-center gap-2">
            <span aria-hidden="true" className={`size-4.5 rounded-md ${colors}`} />
            {label}
          </li>
        ))}
        <li className="text-mauve">All times are campus time.</li>
      </ul>
      {inWeek.length === 0 && <p className="text-lg">No sessions this week.</p>}
      {wide ? (
        <div className="grid grid-cols-[minmax(0,1fr)_17rem] xl:grid-cols-[minmax(0,1fr)_20rem] gap-5 items-start">
          <WeekCalendar {...view} today={today} />
          {details}
        </div>
      ) : (
        <WeekList {...view}>{details}</WeekList>
      )}
    </div>
  );
}

export default MentorWeek;
