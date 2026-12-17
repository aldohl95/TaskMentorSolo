export const canStillCancel = (item, now = Date.now()) => now < Date.parse(item.cancelUntil);

export const isOver = (booking, now = Date.now()) => now >= Date.parse(booking.endsAt);

export const bookingState = (booking, now = Date.now()) => {
  if (booking.status === 'CANCELLED') return 'Cancelled';
  return isOver(booking, now) ? 'Past' : 'Booked';
};

export const upcomingFirst = (bookings, now = Date.now()) => [
  ...bookings.filter((booking) => !isOver(booking, now)),
  ...bookings.filter((booking) => isOver(booking, now)).reverse()
];

const CANCELLED_BY = {
  STUDENT: { STUDENT: 'Cancelled by you', MENTOR: 'Cancelled by the student' },
  MENTOR: { STUDENT: 'Cancelled by your mentor', MENTOR: 'Cancelled by you' }
};

export const cancelledByText = (booking, viewer) =>
  booking.status === 'CANCELLED' ? CANCELLED_BY[booking.cancelledBy]?.[viewer] ?? null : null;
