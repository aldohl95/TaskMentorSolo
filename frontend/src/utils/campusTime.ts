export type NonEmpty<T> = [T, ...T[]];

const asCampusClock = (isoWithOffset: string) => new Date(`${isoWithOffset.slice(0, 16)}:00Z`);

const format = (isoWithOffset: string, options: Intl.DateTimeFormatOptions) =>
  new Intl.DateTimeFormat('en-US', { ...options, timeZone: 'UTC' }).format(asCampusClock(isoWithOffset));

export const campusDate = (isoWithOffset: string) =>
  format(isoWithOffset, { weekday: 'long', month: 'short', day: 'numeric', year: 'numeric' });

export const campusTimeRange = ({ startsAt, endsAt }: { startsAt: string; endsAt: string }) => {
  const time: Intl.DateTimeFormatOptions = { hour: 'numeric', minute: '2-digit' };
  return `${format(startsAt, time)} to ${format(endsAt, time)}`;
};

export const campusClockTime = (isoWithOffset: string) =>
  format(isoWithOffset, { hour: 'numeric', minute: '2-digit' }).replace(/\s/g, ' ');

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
