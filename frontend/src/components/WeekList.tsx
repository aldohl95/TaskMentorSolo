import type { ReactNode } from 'react';
import { campusShortDate, campusTimeRange } from '../utils/campusTime';
import { sessionColors, sessionLabel } from '../utils/sessions';
import type { WeekViewProps } from './WeekCalendar';

function WeekList({ week, bookings, selected, onSelect, children }: Omit<WeekViewProps, 'today'> & { children: ReactNode }) {
  return (
    <div className="space-y-6">
      {week.days
        .filter(({ sessions }) => sessions.length > 0)
        .map(({ date, sessions }) => (
          <section key={date} className="space-y-2.5">
            <h3 className="text-lg font-bold">{campusShortDate(`${date}T00:00`)}</h3>
            {[...sessions]
              .sort((one, other) => one.start - other.start)
              .map(({ session }) => (
                <div key={session.slotId} className="space-y-2.5">
                  <button
                    type="button"
                    aria-pressed={session.slotId === selected}
                    aria-label={`${campusShortDate(session.startsAt)}, ${campusTimeRange(session)}. ${sessionLabel(session, bookings)}`}
                    onClick={() => onSelect(session.slotId)}
                    className={`w-full min-h-14 rounded-2xl px-4 py-3 flex flex-wrap gap-x-4 text-left aria-pressed:ring-3 aria-pressed:ring-peach ${sessionColors(session)}`}
                  >
                    <span className="font-bold">{campusTimeRange(session)}</span>
                    <span>{sessionLabel(session, bookings)}</span>
                  </button>
                  {session.slotId === selected && children}
                </div>
              ))}
          </section>
        ))}
    </div>
  );
}

export default WeekList;
