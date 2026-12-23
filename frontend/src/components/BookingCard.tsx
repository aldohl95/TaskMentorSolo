import type { ReactNode } from 'react';
import type { BookingResponse } from '../api/schemas.ts';
import { bookingState, cancelledByText, placeOf, type BookingState, type Viewer } from '../utils/bookings';
import { campusDate, campusTimeRange } from '../utils/campusTime';
import { QUIET_BUTTON } from '../utils/styles';
import Avatar from './Avatar';

const STATE_COLORS: Record<BookingState, string> = {
  Booked: 'bg-peach-soft',
  Cancelled: 'bg-danger-soft text-danger',
  Past: 'bg-lilac'
};

interface BookingCardProps {
  booking: BookingResponse;
  person: { firstName: string; lastName: string; photoUrl?: string | null };
  viewer: Viewer;
  children?: ReactNode;
}

function BookingCard({ booking, person, viewer, children }: BookingCardProps) {
  const state = bookingState(booking);
  const cancelledBy = cancelledByText(booking, viewer);
  return (
    <li className="py-5 border-t border-line first:border-t-0 space-y-3">
      <div className="flex flex-wrap items-center gap-x-6 gap-y-3">
        <div className="w-full sm:w-52">
          <p className="text-lg font-bold leading-snug">{campusDate(booking.startsAt)}</p>
          <p>{campusTimeRange(booking)}</p>
        </div>
        <div className="flex-1 basis-52 min-w-0 flex items-center gap-3.5">
          <Avatar person={person} />
          <div className="min-w-0">
            <h3 className="font-bold break-words">{person.firstName} {person.lastName}</h3>
            {booking.task && <p className="text-mauve break-words">{booking.task.title}</p>}
            <p className="text-mauve break-words">{placeOf(booking)}</p>
          </div>
        </div>
        {booking.meetingLink && (
          <a href={booking.meetingLink} target="_blank" rel="noopener noreferrer" className={QUIET_BUTTON}>
            Join meeting
          </a>
        )}
        <span className={`px-3 py-1 rounded-full text-sm font-semibold ${STATE_COLORS[state]}`}>{state}</span>
      </div>
      <div className="space-y-2 sm:pl-58 break-words empty:hidden">
        {cancelledBy && (
          <p>
            <span className="font-semibold">{cancelledBy}</span>
            {booking.cancelReason && <>: {booking.cancelReason}</>}
          </p>
        )}
        {children}
      </div>
    </li>
  );
}

export default BookingCard;
