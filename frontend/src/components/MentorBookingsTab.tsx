import { useQuery } from '@tanstack/react-query';
import { mentorBookingsQuery } from '../api/queries.ts';
import { upcomingFirst } from '../utils/bookings';
import BookingCard from './BookingCard';
import Loaded from './Loaded';

function MentorBookingsTab() {
  const bookings = useQuery(mentorBookingsQuery);
  return (
    <div className="bg-white shadow rounded-lg p-6">
      <h2 className="text-2xl font-bold mb-6">Bookings</h2>
      <Loaded query={bookings} what="your bookings">
        {(loaded) =>
          loaded.length === 0 ? (
            <p className="text-gray-600">No bookings yet.</p>
          ) : (
            <div className="space-y-4">
              {upcomingFirst(loaded).map((booking) => (
                <BookingCard key={booking.bookingId} booking={booking} person={booking.student} viewer="MENTOR">
                  {booking.student.major && (
                    <p><span className="font-semibold">Major:</span> {booking.student.major}</p>
                  )}
                  {booking.studentMsg && (
                    <p><span className="font-semibold">Message:</span> {booking.studentMsg}</p>
                  )}
                  {booking.studentEmail && (
                    <p>
                      <span className="font-semibold">Contact:</span>{' '}
                      <a href={`mailto:${booking.studentEmail}`} className="text-indigo-600 underline">
                        {booking.studentEmail}
                      </a>
                    </p>
                  )}
                </BookingCard>
              ))}
            </div>
          )
        }
      </Loaded>
    </div>
  );
}

export default MentorBookingsTab;
