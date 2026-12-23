import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { KEYS, studentBookingsQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { BookingId, BookingResponse } from '../api/schemas.ts';
import bookingService from '../services/bookingService';
import { bookingState, canStillCancel, upcomingFirst } from '../utils/bookings';
import { campusClockTime, campusDate } from '../utils/campusTime';
import type { Notify } from '../utils/notice';
import { describeStanding } from '../utils/standing';
import withNotice from '../utils/withNotice';
import BookSessionDialog from './BookSessionDialog';
import BookingCard from './BookingCard';
import CheckInForm from './CheckInForm';
import HoursToConfirm from './HoursToConfirm';
import Loaded from './Loaded';

function StudentBookingsTab({ onNotice }: { onNotice: Notify }) {
  const bookings = useQuery(studentBookingsQuery);
  const [rebooking, setRebooking] = useState<BookingResponse | null>(null);
  const cancel = useSave(
    ({ bookingId, reason }: { bookingId: BookingId; reason: string }) =>
      bookingService.cancelBooking(bookingId, reason),
    [KEYS.bookings, KEYS.slots]
  );

  const handleCancel = (bookingId: BookingId) => {
    const reason = window.prompt('Cancel this booking? You can tell your mentor why (optional).', '');
    if (reason === null) return;
    return withNotice(onNotice, 'Failed to cancel booking', async () => {
      await cancel.mutateAsync({ bookingId, reason: reason.trim() });
      return 'Booking cancelled';
    });
  };

  return (
    <div className="bg-white shadow rounded-lg p-6">
      <h2 className="text-2xl font-bold mb-6">My Bookings</h2>
      <CheckInForm onNotice={onNotice} />
      <HoursToConfirm onNotice={onNotice} />
      <Loaded query={bookings} what="your bookings">
        {(loaded) =>
          loaded.length === 0 ? (
            <p className="text-gray-600">No bookings yet. Find a mentor to get started!</p>
          ) : (
            <div className="space-y-4">
              {upcomingFirst(loaded).map((booking) => (
                <BookingCard key={booking.bookingId} booking={booking} person={booking.mentor} viewer="STUDENT">
                  <p>{describeStanding(booking.mentor)}</p>
                  {booking.movedAt && (
                    <p className="text-yellow-900">
                      Moved by your mentor on {campusDate(booking.movedAt)}. You can cancel any time before it starts.
                    </p>
                  )}
                  {booking.overlapsBookingIds.map((otherId) => {
                    const other = loaded.find(({ bookingId }) => bookingId === otherId);
                    return (
                      other && (
                        <p key={otherId} className="text-yellow-900">
                          This now overlaps your booking with {other.mentor.firstName} on {campusDate(other.startsAt)} at{' '}
                          {campusClockTime(other.startsAt)}.
                        </p>
                      )
                    );
                  })}
                  {booking.canBookAgain && (
                    <button
                      onClick={() => setRebooking(booking)}
                      className="text-indigo-700 underline hover:text-indigo-800"
                    >
                      Book another time with {booking.mentor.firstName}
                    </button>
                  )}
                  {booking.studentMsg && (
                    <p><span className="font-semibold">Your message:</span> {booking.studentMsg}</p>
                  )}
                  {booking.mentorEmail && (
                    <p>
                      <span className="font-semibold">Contact:</span>{' '}
                      <a href={`mailto:${booking.mentorEmail}`} className="text-indigo-600 underline">
                        {booking.mentorEmail}
                      </a>
                    </p>
                  )}
                  {bookingState(booking) === 'Booked' && (canStillCancel(booking) ? (
                    <button
                      onClick={() => handleCancel(booking.bookingId)}
                      className="mt-1 px-3 py-1 text-sm border border-red-300 text-red-700 rounded-md hover:bg-red-50"
                    >
                      Cancel booking
                    </button>
                  ) : (
                    <p className="text-gray-500">
                      It is too late to cancel. If you can&apos;t make it, email your mentor.
                    </p>
                  ))}
                </BookingCard>
              ))}
            </div>
          )
        }
      </Loaded>
      {rebooking && (
        <BookSessionDialog
          key={rebooking.bookingId}
          mentor={rebooking.mentor}
          course={null}
          onClose={() => setRebooking(null)}
          onBooked={() => {
            setRebooking(null);
            onNotice({ kind: 'success', text: 'Session booked' });
          }}
        />
      )}
    </div>
  );
}

export default StudentBookingsTab;
