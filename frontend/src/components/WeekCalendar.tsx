import type { BookingResponse, SlotId, SlotResponse } from '../api/schemas.ts';
import { campusClockTime, campusDayLabel, campusShortDate, campusTimeRange } from '../utils/campusTime';
import { sessionColors, sessionLabel } from '../utils/sessions';
import type { layWeek } from '../utils/week';

const HOUR_PX = 72;
const SHORTEST_PX = 32;

export interface WeekViewProps {
  week: ReturnType<typeof layWeek<SlotResponse>>;
  today: string;
  bookings: BookingResponse[];
  selected: SlotId | null;
  onSelect: (slotId: SlotId) => void;
}

const hourLabel = (hour: number) => `${hour % 12 === 0 ? 12 : hour % 12} ${hour < 12 || hour === 24 ? 'AM' : 'PM'}`;

function WeekCalendar({ week, today, bookings, selected, onSelect }: WeekViewProps) {
  const hours = Array.from({ length: week.toHour - week.fromHour }, (_, index) => week.fromHour + index);
  const height = hours.length * HOUR_PX;
  return (
    <div className="overflow-x-auto rounded-3xl bg-white">
      <div
        className="grid min-w-150"
        style={{ gridTemplateColumns: `4rem repeat(${week.days.length}, minmax(0, 1fr))` }}
      >
        <div aria-hidden="true" className="pt-12">
          {hours.map((hour) => (
            <p key={hour} style={{ height: HOUR_PX }} className="pr-2 text-right text-[0.8125rem] text-mauve">
              {hourLabel(hour)}
            </p>
          ))}
        </div>
        {week.days.map(({ date, sessions }) => (
          <section key={date} className={`border-l border-line ${date === today ? 'bg-dawn' : ''}`}>
            <h3 className="h-12 px-2.5 pt-3 border-b border-line font-bold">{campusDayLabel(date)}</h3>
            <div className="relative" style={{ height }}>
              {hours.slice(1).map((hour) => (
                <div
                  key={hour}
                  aria-hidden="true"
                  className="absolute inset-x-0 border-t border-line/60"
                  style={{ top: (hour - week.fromHour) * HOUR_PX }}
                />
              ))}
              {sessions.map(({ session, start, minutes }) => (
                <button
                  key={session.slotId}
                  type="button"
                  aria-pressed={session.slotId === selected}
                  aria-label={`${campusShortDate(session.startsAt)}, ${campusTimeRange(session)}. ${sessionLabel(session, bookings)}`}
                  onClick={() => onSelect(session.slotId)}
                  style={{
                    top: (start / 60 - week.fromHour) * HOUR_PX + 1,
                    height: Math.max(SHORTEST_PX, (minutes / 60) * HOUR_PX - 3)
                  }}
                  className={`absolute inset-x-1 overflow-hidden rounded-[0.625rem] px-2 text-left text-[0.8125rem] leading-tight hover:z-10 aria-pressed:ring-3 aria-pressed:ring-peach aria-pressed:z-10 ${minutes < 45 ? 'whitespace-nowrap text-ellipsis' : ''} ${sessionColors(session)}`}
                >
                  <span className="font-bold">{campusClockTime(session.startsAt).replace(/ [AP]M$/, '')}</span>{' '}
                  {sessionLabel(session, bookings)}
                </button>
              ))}
            </div>
          </section>
        ))}
      </div>
    </div>
  );
}

export default WeekCalendar;
