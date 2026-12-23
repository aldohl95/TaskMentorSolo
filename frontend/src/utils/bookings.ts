import type { BookingResponse, CancelledBy } from '../api/schemas.ts';

export type BookingState = 'Booked' | 'Cancelled' | 'Past';
export type Viewer = 'STUDENT' | 'MENTOR';

export const canStillCancel = (item: { cancelUntil: string }, now = Date.now()) => now < Date.parse(item.cancelUntil);

export const isOver = (booking: Pick<BookingResponse, 'endsAt'>, now = Date.now()) => now >= Date.parse(booking.endsAt);

export const bookingState = (booking: Pick<BookingResponse, 'status' | 'endsAt'>, now = Date.now()): BookingState => {
  if (booking.status === 'CANCELLED') return 'Cancelled';
  return isOver(booking, now) ? 'Past' : 'Booked';
};

export const upcomingFirst = <T extends Pick<BookingResponse, 'endsAt'>>(bookings: T[], now = Date.now()): T[] => [
  ...bookings.filter((booking) => !isOver(booking, now)),
  ...bookings.filter((booking) => isOver(booking, now)).reverse()
];

export const nextBooking = (bookings: BookingResponse[], now: number) =>
  bookings
    .filter((booking) => bookingState(booking, now) === 'Booked')
    .sort((one, other) => Date.parse(one.startsAt) - Date.parse(other.startsAt))[0];

export const placeOf = ({ mode, building, room }: Pick<BookingResponse, 'mode' | 'building' | 'room'>) =>
  mode === 'IN_PERSON' ? `${building} ${room}` : 'Online';

const CANCELLED_BY: Record<CancelledBy, Record<Viewer, string>> = {
  STUDENT: { STUDENT: 'Cancelled by you', MENTOR: 'Cancelled by the student' },
  MENTOR: { STUDENT: 'Cancelled by your mentor', MENTOR: 'Cancelled by you' },
  ADMIN: { STUDENT: 'No longer available', MENTOR: 'Cancelled by an admin' }
};

export const cancelledByText = (
  booking: { status: BookingResponse['status']; cancelledBy?: CancelledBy | null },
  viewer: Viewer
): string | null =>
  booking.status === 'CANCELLED' && booking.cancelledBy ? CANCELLED_BY[booking.cancelledBy][viewer] : null;
