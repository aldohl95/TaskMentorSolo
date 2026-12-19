import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { KEYS, openTimesQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import bookingService from '../services/bookingService';
import getErrorMessage from '../utils/errorMessage';
import { campusDate, campusTimeRange, groupByCampusDate } from '../utils/campusTime';
import { canStillCancel } from '../utils/bookings';
import type { MentorProfileResponse, SlotId } from '../api/schemas.ts';
import Loaded from './Loaded';

const INPUT_CLASS =
  'w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500';

interface BookSessionDialogProps {
  mentor: MentorProfileResponse;
  onClose: () => void;
  onBooked: () => void;
}

function BookSessionDialog({ mentor, onClose, onBooked }: BookSessionDialogProps) {
  const openTimes = useQuery(openTimesQuery(mentor.mentorId));
  const book = useSave(bookingService.createBooking, [KEYS.bookings, KEYS.slots]);
  const [selectedId, setSelectedId] = useState<SlotId | null>(null);
  const [taskId, setTaskId] = useState('');
  const [studentMsg, setStudentMsg] = useState('');
  const [error, setError] = useState('');
  const selected = openTimes.data?.find((slot) => slot.slotId === selectedId);

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (!selected) return;
    setError('');
    try {
      await book.mutateAsync({
        slotId: selected.slotId,
        taskId: mentor.tasks?.find((task) => String(task.taskId) === taskId)?.taskId ?? null,
        studentMsg: studentMsg.trim() || null
      });
      onBooked();
    } catch (err) {
      setError(getErrorMessage(err, 'Failed to book this session'));
      setSelectedId(null);
    }
  };

  return (
    <div className="fixed inset-0 bg-black/50 flex items-center justify-center p-4 z-50">
      <div
        role="dialog"
        aria-modal="true"
        aria-labelledby="book-session-title"
        className="bg-white rounded-lg p-6 max-w-lg w-full max-h-[90vh] overflow-y-auto"
      >
        <h2 id="book-session-title" className="text-2xl font-bold mb-1">Book Session with {mentor.firstName}</h2>
        <p className="text-sm text-gray-600 mb-4">All times are campus time.</p>
        {error && <div role="alert" className="mb-4 p-3 rounded bg-red-50 text-red-800 text-sm">{error}</div>}

        <form onSubmit={handleSubmit} className="space-y-4">
          <fieldset>
            <legend className="text-sm font-medium text-gray-700 mb-1">Open times</legend>
            <Loaded query={openTimes} what="open times">
              {(slots) =>
                slots.length === 0 ? (
                  <p className="text-sm text-gray-600">No open times right now.</p>
                ) : (
                  <div className="max-h-64 overflow-y-auto space-y-3">
                    {groupByCampusDate(slots).map((day) => (
                      <div key={day[0].slotId}>
                        <h3 className="text-sm font-semibold text-gray-900 mb-1">{campusDate(day[0].startsAt)}</h3>
                        {day.map((slot) => (
                          <label key={slot.slotId} className="flex items-center gap-2 py-1 text-sm text-gray-700">
                            <input
                              type="radio"
                              name="slot"
                              required
                              checked={selectedId === slot.slotId}
                              onChange={() => setSelectedId(slot.slotId)}
                            />
                            <span className="font-medium">{campusTimeRange(slot)}</span>
                            <span>{slot.mode === 'IN_PERSON' ? `${slot.building} ${slot.room}` : 'Online'}</span>
                            <span className="ml-auto text-gray-500">
                              {slot.seatsLeft} {slot.seatsLeft === 1 ? 'seat' : 'seats'} left
                            </span>
                          </label>
                        ))}
                      </div>
                    ))}
                  </div>
                )
              }
            </Loaded>
          </fieldset>

          {mentor.tasks && mentor.tasks.length > 0 && (
            <label className="block text-sm font-medium text-gray-700">
              <span className="block mb-1">Task (optional)</span>
              <select value={taskId} onChange={(e) => setTaskId(e.target.value)} className={INPUT_CLASS}>
                <option value="">No specific task</option>
                {mentor.tasks.map((task) => (
                  <option key={task.taskId} value={task.taskId}>{task.title}</option>
                ))}
              </select>
            </label>
          )}

          <label className="block text-sm font-medium text-gray-700">
            <span className="block mb-1">Message (optional)</span>
            <textarea
              rows={3}
              maxLength={1000}
              value={studentMsg}
              onChange={(e) => setStudentMsg(e.target.value)}
              placeholder="Tell the mentor what you need help with..."
              className={INPUT_CLASS}
            />
          </label>

          {selected && !canStillCancel(selected) && (
            <div role="alert" className="p-3 rounded bg-yellow-50 text-yellow-900 text-sm">
              This session starts soon, so you won&apos;t be able to cancel it.
            </div>
          )}

          <div className="flex gap-2">
            <button
              type="button"
              onClick={onClose}
              className="flex-1 py-2 px-4 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300"
            >
              Close
            </button>
            <button
              type="submit"
              disabled={book.isPending || !selected}
              className="flex-1 py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
            >
              {book.isPending ? 'Booking...' : 'Book'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

export default BookSessionDialog;
