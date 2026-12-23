import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { KEYS, studentBookingsQuery } from '../api/queries.ts';
import type { BookingId, BookingResponse } from '../api/schemas.ts';
import useSave from '../api/useSave.ts';
import bookingService from '../services/bookingService';
import { bookingState, canStillCancel, isOver, upcomingFirst } from '../utils/bookings';
import { campusClockTime, campusDate, cancelMoment } from '../utils/campusTime';
import { SESSION_BOOKED, type Notify } from '../utils/notice';
import { sessionTime } from '../utils/sessionTime';
import { describeStanding } from '../utils/standing';
import { CARD, DANGER_BUTTON, LINK, PAGE_TITLE, SECTION_TITLE, WARNING_NOTICE } from '../utils/styles';
import BookSessionDialog from './BookSessionDialog';
import BookingCard from './BookingCard';
import CheckInForm from './CheckInForm';
import ConfirmDialog from './ConfirmDialog';
import HoursToConfirm from './HoursToConfirm';
import Loaded from './Loaded';

function StudentBookingsTab({ onNotice }: { onNotice: Notify }) {
  const bookings = useQuery(studentBookingsQuery);
  const [rebooking, setRebooking] = useState<BookingResponse | null>(null);
  const [cancelling, setCancelling] = useState<BookingResponse | null>(null);
  const cancel = useSave(
    ({ bookingId, reason }: { bookingId: BookingId; reason: string }) =>
      bookingService.cancelBooking(bookingId, reason),
    [KEYS.bookings, KEYS.slots]
  );

  const card = (booking: BookingResponse, loaded: BookingResponse[]) => (
      <BookingCard key={booking.bookingId} booking={booking} person={booking.mentor} viewer="STUDENT">
        <p>{describeStanding(booking.mentor)}</p>
        {booking.movedAt && (
          <p className={WARNING_NOTICE}>
            Moved by your mentor on {campusDate(booking.movedAt)}. You can cancel any time before it starts.
          </p>
        )}
        {booking.overlapsBookingIds.map((otherId) => {
          const other = loaded.find(({ bookingId }) => bookingId === otherId);
          return (
            other && (
              <p key={otherId} className={WARNING_NOTICE}>
                This now overlaps your booking with {other.mentor.firstName} on {campusDate(other.startsAt)} at{' '}
                {campusClockTime(other.startsAt)}.
              </p>
            )
          );
        })}
        {booking.canBookAgain && (
          <button
            type="button"
            onClick={() => setRebooking(booking)}
            className={LINK}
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
            <a href={`mailto:${booking.mentorEmail}`} className={LINK}>
              {booking.mentorEmail}
            </a>
          </p>
        )}
        {bookingState(booking) === 'Booked' && (canStillCancel(booking) ? (
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              onClick={() => setCancelling(booking)}
              className={DANGER_BUTTON}
            >
              Cancel booking
            </button>
            <span className="text-mauve">until {cancelMoment(booking)}</span>
          </div>
        ) : (
          <p className="text-mauve">
            It is too late to cancel. If you can&apos;t make it, email your mentor.
          </p>
        ))}
      </BookingCard>
  );

  return (
    <div className="space-y-7">
      <h1 className={PAGE_TITLE}>My bookings</h1>
      <CheckInForm onNotice={onNotice} />
      <HoursToConfirm answered={false} onNotice={onNotice} />
      <Loaded query={bookings} what="your bookings">
        {(loaded) => {
          const ordered = upcomingFirst(loaded);
          const groups = [
            { title: 'Coming up', items: ordered.filter((booking) => !isOver(booking)) },
            { title: 'Past', items: ordered.filter((booking) => isOver(booking)) }
          ].filter(({ items }) => items.length > 0);
          return groups.length === 0 ? (
            <p className="text-lg">No bookings yet. Find a tutor to get started!</p>
          ) : (
            groups.map(({ title, items }) => (
              <section key={title} className="space-y-3.5">
                <h2 className={SECTION_TITLE}>{title}</h2>
                <ul className={`${CARD} py-1! sm:py-2!`}>{items.map((booking) => card(booking, loaded))}</ul>
              </section>
            ))
          );
        }}
      </Loaded>
      <HoursToConfirm answered onNotice={onNotice} />
      {cancelling && (
        <ConfirmDialog
          title="Cancel this booking?"
          text={`${cancelling.mentor.firstName} ${cancelling.mentor.lastName}, ${sessionTime(cancelling)}`}
          reason={{ label: 'Tell your mentor why (optional)', required: false }}
          confirm="Cancel booking"
          keep="Keep booking"
          failure="Failed to cancel booking"
          onConfirm={async (reason) => {
            await cancel.mutateAsync({ bookingId: cancelling.bookingId, reason });
            return 'Booking cancelled';
          }}
          onNotice={onNotice}
          onClose={() => setCancelling(null)}
        />
      )}
      {rebooking && (
        <BookSessionDialog
          key={rebooking.bookingId}
          mentor={rebooking.mentor}
          course={null}
          onClose={() => setRebooking(null)}
          onBooked={() => {
            setRebooking(null);
            onNotice(SESSION_BOOKED);
          }}
        />
      )}
    </div>
  );
}

export default StudentBookingsTab;
