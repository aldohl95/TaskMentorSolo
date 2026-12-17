import { campusDate, campusTimeRange } from '../utils/campusTime';
import type { ReactNode } from 'react';
import { bookingState, cancelledByText, type BookingState, type Viewer } from '../utils/bookings';
import type { BookingResponse } from '../types/api.ts';

const STATE_COLORS: Record<BookingState, string> = {
  Booked: 'bg-green-100 text-green-800',
  Cancelled: 'bg-gray-200 text-gray-600',
  Past: 'bg-blue-100 text-blue-800'
};

interface BookingCardProps {
  booking: BookingResponse;
  person: { firstName: string; lastName: string };
  viewer: Viewer;
  children?: ReactNode;
}

function BookingCard({ booking, person, viewer, children }: BookingCardProps) {
  const state = bookingState(booking);
  const cancelledBy = cancelledByText(booking, viewer);
  return (
    <div className="border border-gray-200 rounded-lg p-4">
      <div className="flex justify-between items-start mb-2">
        <div>
          <h3 className="font-bold text-lg">{person.firstName} {person.lastName}</h3>
          {booking.task && <p className="text-sm text-gray-600">{booking.task.title}</p>}
        </div>
        <span className={`px-3 py-1 rounded-full text-xs font-semibold ${STATE_COLORS[state]}`}>{state}</span>
      </div>
      <div className="space-y-2 text-sm text-gray-700">
        <p>
          <span className="font-semibold">When:</span> {campusDate(booking.startsAt)},{' '}
          {campusTimeRange(booking.startsAt, booking.endsAt)}
        </p>
        <p>
          <span className="font-semibold">Where:</span>{' '}
          {booking.mode === 'IN_PERSON' ? `${booking.building} ${booking.room}` : 'Online'}
          {booking.meetingLink && (
            <>
              {' '}
              <a href={booking.meetingLink} target="_blank" rel="noopener noreferrer" className="text-indigo-600 underline">
                Join meeting
              </a>
            </>
          )}
        </p>
        {cancelledBy && (
          <p>
            <span className="font-semibold">{cancelledBy}</span>
            {booking.cancelReason && <>: {booking.cancelReason}</>}
          </p>
        )}
        {children}
      </div>
    </div>
  );
}

export default BookingCard;
