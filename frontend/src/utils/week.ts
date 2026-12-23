import type { DayOfWeek } from '../api/schemas.ts';
import { toMinutes } from './clockTime.ts';
import { dayName } from './dayName.ts';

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

const MOST_WEEKS = 26;

type Plan = { problem: string } | { perDay: number; days: number; total: number; first: string; last: string };

export const publishPlan = (hours: Hours, now: string): Plan | null => {
  const { dayOfWeek, startTime, endTime, startDate, endDate } = hours;
  const length = Number(hours.slotMinutes);
  if (!startTime || !endTime || !startDate || !endDate || !(length > 0)) return null;
  const from = toMinutes(startTime);
  const window = toMinutes(endTime) - from;
  if (window <= 0) return { problem: 'The end time must be after the start time.' };
  if (endDate < startDate) return { problem: 'The last date must not be before the first date.' };
  if (endDate > shiftDays(startDate, MOST_WEEKS * 7)) return { problem: `You can publish at most ${MOST_WEEKS} weeks at a time.` };
  if (window % length !== 0) return { problem: `These times don’t divide evenly into ${length}-minute sessions.` };

  const perDay = window / length;
  const [today = '', clock = ''] = now.split('T');
  const upcoming = (date: string) => {
    if (date !== today) return date > today ? perDay : 0;
    return Array.from({ length: perDay }, (_, index) => from + index * length).filter((start) => start > toMinutes(clock)).length;
  };
  const dates: string[] = [];
  let date = shiftDays(startDate, (DAY_NUMBER[dayOfWeek] - new Date(startDate).getUTCDay() + 7) % 7);
  for (; date <= endDate; date = shiftDays(date, 7)) {
    if (upcoming(date) > 0) dates.push(date);
  }
  const [first] = dates;
  const last = dates.at(-1);
  if (!first || !last) return { problem: `No upcoming ${dayName(dayOfWeek)} falls within these dates.` };
  return { perDay, days: dates.length, total: dates.reduce((sum, each) => sum + upcoming(each), 0), first, last };
};
