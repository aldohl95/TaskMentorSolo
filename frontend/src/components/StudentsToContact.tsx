import { campusDate, campusTimeRange } from '../utils/campusTime';
import type { ContactList } from '../utils/contactList';

interface StudentsToContactProps {
  list: ContactList;
  onClose: () => void;
}

function StudentsToContact({ list: { mentorName, course, cancelledBookings }, onClose }: StudentsToContactProps) {
  return (
    <section className="mb-6 p-4 rounded border border-yellow-300 bg-yellow-50 text-sm text-yellow-900 break-words">
      <h2 className="font-bold text-lg">Tell these students</h2>
      <p>
        Their {course ? `${course} sessions` : 'sessions'} with {mentorName} were cancelled, and nobody has emailed them. This list is
        gone once you close it or leave the page.
      </p>
      <ul className="my-3 space-y-2">
        {cancelledBookings.map((booking) => (
          <li key={booking.bookingId}>
            <span className="font-semibold">{booking.firstName} {booking.lastName}</span>{' '}
            <a href={`mailto:${booking.email}`} className="text-indigo-600 underline">{booking.email}</a>
            <p>{campusDate(booking.startsAt)}, {campusTimeRange(booking)}</p>
          </li>
        ))}
      </ul>
      <button
        type="button"
        onClick={onClose}
        className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300"
      >
        Close list
      </button>
    </section>
  );
}

export default StudentsToContact;
