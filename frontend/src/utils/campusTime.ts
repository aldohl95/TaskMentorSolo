const asCampusClock = (isoWithOffset: string) => new Date(`${isoWithOffset.slice(0, 16)}:00Z`);

const format = (isoWithOffset: string, options: Intl.DateTimeFormatOptions) =>
  new Intl.DateTimeFormat('en-US', { ...options, timeZone: 'UTC' }).format(asCampusClock(isoWithOffset));

export const campusDate = (isoWithOffset: string) =>
  format(isoWithOffset, { weekday: 'long', month: 'short', day: 'numeric', year: 'numeric' });

export const campusTimeRange = (startsAt: string, endsAt: string) => {
  const time: Intl.DateTimeFormatOptions = { hour: 'numeric', minute: '2-digit' };
  return `${format(startsAt, time)} to ${format(endsAt, time)}`;
};

export const groupByCampusDate = <T extends { startsAt: string }>(slots: T[]): T[][] => {
  const days = new Map<string, T[]>();
  slots.forEach((slot) => {
    const key = slot.startsAt.slice(0, 10);
    days.set(key, [...(days.get(key) || []), slot]);
  });
  return [...days.values()];
};
