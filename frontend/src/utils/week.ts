import type { DayOfWeek } from '../api/schemas.ts';

const DAY_MS = 86_400_000;
const FIRST_HOUR = 9;
const LAST_HOUR = 17;
const DAY_NUMBER: Record<DayOfWeek, number> = {
  SUNDAY: 0, MONDAY: 1, TUESDAY: 2, WEDNESDAY: 3, THURSDAY: 4, FRIDAY: 5, SATURDAY: 6
};

export const shiftDays = (date: string, days: number) => new Date(Date.parse(date) + days * DAY_MS).toISOString().slice(0, 10);

export const mondayOf = (date: string) => shiftDays(date, -((new Date(date).getUTCDay() + 6) % 7));

interface Timed {
  startsAt: string;
  endsAt: string;
  status: string;
}

export interface Placed<T> {
  session: T;
  start: number;
  minutes: number;
}

const place = <T extends Timed>(session: T): Placed<T> => ({
  session,
  start: Number(session.startsAt.slice(11, 13)) * 60 + Number(session.startsAt.slice(14, 16)),
  minutes: (Date.parse(session.endsAt) - Date.parse(session.startsAt)) / 60_000
});

const overlap = (one: Timed, other: Timed) =>
  Date.parse(one.startsAt) < Date.parse(other.endsAt) && Date.parse(other.startsAt) < Date.parse(one.endsAt);

export const layWeek = <T extends Timed>(sessions: T[], monday: string) => {
  const inWeek = sessions.filter(({ startsAt }) => mondayOf(startsAt.slice(0, 10)) === monday);
  const shown = inWeek.filter(
    (session) => session.status !== 'CANCELLED' || !inWeek.some((other) => other.status !== 'CANCELLED' && overlap(session, other))
  );
  const placed = shown.map(place);
  const weekend = shown.some(({ startsAt }) => startsAt.slice(0, 10) >= shiftDays(monday, 5));
  const days = Array.from({ length: weekend ? 7 : 5 }, (_, index) => {
    const date = shiftDays(monday, index);
    return { date, sessions: placed.filter(({ session }) => session.startsAt.startsWith(date)) };
  });
  return {
    days,
    fromHour: Math.min(FIRST_HOUR, ...placed.map(({ start }) => Math.floor(start / 60))),
    toHour: Math.min(24, Math.max(LAST_HOUR, ...placed.map(({ start, minutes }) => Math.ceil((start + minutes) / 60))))
  };
};

interface Hours {
  dayOfWeek: DayOfWeek;
  startTime: string;
  endTime: string;
  startDate: string;
  endDate: string;
  slotMinutes: string;
}

const clockMinutes = (time: string) => Number(time.slice(0, 2)) * 60 + Number(time.slice(3, 5));

export const publishPlan = ({ dayOfWeek, startTime, endTime, startDate, endDate, slotMinutes }: Hours, today: string) => {
  const length = Number(slotMinutes);
  if (!startTime || !endTime || !startDate || !endDate || !(length > 0)) return null;
  const perDay = Math.floor((clockMinutes(endTime) - clockMinutes(startTime)) / length);
  const from = startDate > today ? startDate : today;
  const first = shiftDays(from, (DAY_NUMBER[dayOfWeek] - new Date(from).getUTCDay() + 7) % 7);
  const days = Math.floor((Date.parse(endDate) - Date.parse(first)) / (7 * DAY_MS)) + 1;
  return perDay > 0 && days > 0 ? { perDay, days, total: perDay * days } : null;
};
