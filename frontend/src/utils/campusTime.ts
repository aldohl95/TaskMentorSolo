import { shiftDays } from './week.ts';

export type NonEmpty<T> = [T, ...T[]];

const asCampusClock = (isoWithOffset: string) => new Date(`${isoWithOffset.slice(0, 16)}:00Z`);

const format = (isoWithOffset: string, options: Intl.DateTimeFormatOptions) =>
  new Intl.DateTimeFormat('en-US', { ...options, timeZone: 'UTC' }).format(asCampusClock(isoWithOffset));

export const campusDate = (isoWithOffset: string) =>
  format(isoWithOffset, { weekday: 'long', month: 'short', day: 'numeric', year: 'numeric' });

export const campusShortDate = (isoWithOffset: string) =>
  format(isoWithOffset, { weekday: 'long', month: 'short', day: 'numeric' });

export const campusTimeRange = ({ startsAt, endsAt }: { startsAt: string; endsAt: string }) => {
  const time: Intl.DateTimeFormatOptions = { hour: 'numeric', minute: '2-digit' };
  return `${format(startsAt, time)} to ${format(endsAt, time)}`;
};

export const campusClockTime = (isoWithOffset: string) =>
  format(isoWithOffset, { hour: 'numeric', minute: '2-digit' }).replace(/\s/g, ' ');

export const campusDayLabel = (date: string) => format(`${date}T00:00`, { weekday: 'short', day: 'numeric' }).split(' ').reverse().join(' ');

export const weekLabel = (from: string, to: string) => {
  const day = (date: string, options: Intl.DateTimeFormatOptions) => format(`${date}T00:00`, options);
  const end = day(to, from.slice(0, 7) === to.slice(0, 7) ? { day: 'numeric' } : { month: 'long', day: 'numeric' });
  return `${day(from, { month: 'long', day: 'numeric' })} to ${end}`;
};

const offsetMinutes = (isoWithOffset: string) => {
  const [, sign, hours, minutes] = /([+-])(\d{2}):(\d{2})$/.exec(isoWithOffset) ?? [];
  return (sign === '-' ? -1 : 1) * (Number(hours ?? 0) * 60 + Number(minutes ?? 0));
};

export const campusDayOf = (now: number, near: string) =>
  new Date(now + offsetMinutes(near) * 60_000).toISOString().slice(0, 10);

export const browserClock = (now: number) =>
  new Date(now - new Date(now).getTimezoneOffset() * 60_000).toISOString().slice(0, 16);

export const browserDay = (now: number) => browserClock(now).slice(0, 10);

const nearDay = (startsAt: string, now: number) => {
  const today = campusDayOf(now, startsAt);
  const day = startsAt.slice(0, 10);
  if (day === today) return 'today';
  return day === shiftDays(today, 1) ? 'tomorrow' : null;
};

export const whenInWords = (startsAt: string, now: number) => nearDay(startsAt, now) ?? `on ${campusShortDate(startsAt)}`;

const NEAR_DAY = { today: 'Today', tomorrow: 'Tomorrow' };

export const dayAndTime = (startsAt: string, now: number) => {
  const near = nearDay(startsAt, now);
  return `${near ? NEAR_DAY[near] : campusShortDate(startsAt)}, ${campusClockTime(startsAt)}`;
};

export const cancelMoment = ({ startsAt, cancelUntil }: { startsAt: string; cancelUntil: string }) =>
  cancelUntil.slice(0, 10) === startsAt.slice(0, 10)
    ? campusClockTime(cancelUntil)
    : `${campusShortDate(cancelUntil)}, ${campusClockTime(cancelUntil)}`;

export const clockTimeLabel = (clockTime: string) => campusClockTime(`2000-01-01T${clockTime}`);

export const groupByCampusDate = <T extends { startsAt: string }>(slots: T[]): NonEmpty<T>[] => {
  const days = new Map<string, NonEmpty<T>>();
  slots.forEach((slot) => {
    const key = slot.startsAt.slice(0, 10);
    const day = days.get(key);
    days.set(key, day ? [...day, slot] : [slot]);
  });
  return [...days.values()];
};
