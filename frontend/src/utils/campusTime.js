const asCampusClock = (isoWithOffset) => new Date(`${isoWithOffset.slice(0, 16)}:00Z`);

const format = (isoWithOffset, options) =>
  new Intl.DateTimeFormat('en-US', { ...options, timeZone: 'UTC' }).format(asCampusClock(isoWithOffset));

export const campusDate = (isoWithOffset) =>
  format(isoWithOffset, { weekday: 'long', month: 'short', day: 'numeric', year: 'numeric' });

export const campusTimeRange = (startsAt, endsAt) => {
  const time = { hour: 'numeric', minute: '2-digit' };
  return `${format(startsAt, time)} to ${format(endsAt, time)}`;
};

export const groupByCampusDate = (slots) => {
  const days = new Map();
  slots.forEach((slot) => {
    const key = slot.startsAt.slice(0, 10);
    days.set(key, [...(days.get(key) || []), slot]);
  });
  return [...days.values()];
};
