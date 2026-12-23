import { campusDate, campusTimeRange } from '../utils/campusTime';
import type { ContactList } from '../utils/contactList';
import { LINK, QUIET_BUTTON, WARNING_NOTICE } from '../utils/styles';

interface StudentsToContactProps {
  list: ContactList;
  onClose: () => void;
}

function StudentsToContact({ list: { mentorName, course, cancelledBookings }, onClose }: StudentsToContactProps) {
  return (
    <section className={`mb-6 break-words ${WARNING_NOTICE}`}>
      <h2 className="text-lg font-bold break-words">Tell these students</h2>
      <p>
        Their {course ? `${course} sessions` : 'sessions'} with {mentorName} were cancelled, and nobody has emailed them. This list is
        gone once you close it or leave the page.
      </p>
      <ul className="my-3 space-y-2">
        {cancelledBookings.map((booking) => (
          <li key={booking.bookingId}>
            <span className="font-semibold">{booking.firstName} {booking.lastName}</span>{' '}
            <a href={`mailto:${booking.email}`} className={LINK}>{booking.email}</a>
            <p>{campusDate(booking.startsAt)}, {campusTimeRange(booking)}</p>
          </li>
        ))}
      </ul>
      <button
        type="button"
        onClick={onClose}
        className={`${QUIET_BUTTON} bg-white!`}
      >
        Close list
      </button>
    </section>
  );
}

export default StudentsToContact;
