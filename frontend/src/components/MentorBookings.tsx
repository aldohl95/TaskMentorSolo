import type { UseQueryResult } from '@tanstack/react-query';
import type { BookingResponse } from '../api/schemas.ts';
import { bookingState, upcomingFirst } from '../utils/bookings';
import { CARD, LINK, SECTION_TITLE } from '../utils/styles';
import BookingCard from './BookingCard';
import Loaded from './Loaded';

function MentorBookings({ bookings, all }: { bookings: UseQueryResult<BookingResponse[]>; all: boolean }) {
  return (
    <section aria-labelledby="mentor-bookings" className="space-y-3.5">
      <h2 id="mentor-bookings" className={SECTION_TITLE}>{all ? 'Bookings' : 'Past and cancelled bookings'}</h2>
      <Loaded query={bookings} what="your bookings">
        {(loaded) => {
          const shown = upcomingFirst(loaded).filter((booking) => all || bookingState(booking) !== 'Booked');
          return shown.length === 0 ? (
            <p>{all ? 'No bookings yet.' : 'None yet.'}</p>
          ) : (
            <ul className={`${CARD} py-1! sm:py-2!`}>
              {shown.map((booking) => (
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
                      <a href={`mailto:${booking.studentEmail}`} className={LINK}>{booking.studentEmail}</a>
                    </p>
                  )}
                </BookingCard>
              ))}
            </ul>
          );
        }}
      </Loaded>
    </section>
  );
}

export default MentorBookings;
