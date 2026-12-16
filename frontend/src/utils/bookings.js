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
