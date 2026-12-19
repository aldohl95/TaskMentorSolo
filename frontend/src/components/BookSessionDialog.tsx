import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { KEYS, mentorToBookQuery, openTimesQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import bookingService from '../services/bookingService';
import getErrorMessage from '../utils/errorMessage';
import { campusDate, campusTimeRange, groupByCampusDate } from '../utils/campusTime';
import { canStillCancel } from '../utils/bookings';
import { courseName, courseNames } from '../utils/courseName';
import type { MentorProfileResponse, OpenSlotResponse, SlotId, SubjectId, TaskResponse } from '../api/schemas.ts';
import { INPUT_CLASS } from '../utils/inputClass';
import Loaded from './Loaded';

interface BookSessionDialogProps {
  mentor: MentorProfileResponse;
  course: { subjectId: SubjectId; number: string } | null;
  onClose: () => void;
  onBooked: () => void;
}

const allows = (slot: OpenSlotResponse, task: TaskResponse | null) =>
  !slot.coursesOnly || slot.courses.some(({ courseId }) => courseId === task?.course?.courseId);

function BookSessionDialog({ mentor, course, onClose, onBooked }: BookSessionDialogProps) {
  const openTimes = useQuery(openTimesQuery(mentor.mentorId));
  const book = useSave(bookingService.createBooking, [KEYS.bookings, KEYS.slots, KEYS.mentorSearch, KEYS.tutored]);
  const [selectedId, setSelectedId] = useState<SlotId | null>(null);
  const latest = useQuery(mentorToBookQuery(mentor));
  const tasks = latest.data?.tasks ?? [];
  const [task, setTask] = useState<TaskResponse | null>(
    () =>
      mentor.tasks?.find(
        (offered) =>
          course && offered.course?.subjectId === course.subjectId && offered.course.number === course.number
      ) ?? null
  );
  const taskGone = task !== null && !tasks.some((offered) => offered.taskId === task.taskId);
  const [studentMsg, setStudentMsg] = useState('');
  const [error, setError] = useState('');
  const selected = openTimes.data?.find((slot) => slot.slotId === selectedId && allows(slot, task));

  const handleTopic = (chosen: TaskResponse | null) => {
    setTask(chosen);
    if (!selected || !allows(selected, chosen)) setSelectedId(null);
  };

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (!selected || taskGone) return;
    setError('');
    try {
      await book.mutateAsync({
        slotId: selected.slotId,
        taskId: task?.taskId ?? null,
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
          {(tasks.length > 0 || taskGone) && (
            <label className="block text-sm font-medium text-gray-700">
              <span className="block mb-1">What do you need help with?</span>
              <select
                value={task?.taskId ?? ''}
                onChange={(e) => handleTopic(tasks.find((offered) => String(offered.taskId) === e.target.value) ?? null)}
                className={INPUT_CLASS}
              >
                <option value="">No specific topic</option>
                {taskGone && <option value={task.taskId} disabled>{task.title} (no longer offered)</option>}
                {tasks.map((offered) => (
                  <option key={offered.taskId} value={offered.taskId}>{offered.title}</option>
                ))}
              </select>
            </label>
          )}
          {taskGone && (
            <div role="alert" className="p-3 rounded bg-yellow-50 text-yellow-900 text-sm">
              {mentor.firstName} no longer offers “{task.title}”. Choose something else, or no specific topic.
            </div>
          )}

          <fieldset>
            <legend className="text-sm font-medium text-gray-700 mb-1">Open times</legend>
            <Loaded query={openTimes} what="open times">
              {(slots) =>
                slots.length === 0 ? (
                  <p className="text-sm text-gray-600">No open times right now.</p>
                ) : !slots.some((slot) => allows(slot, task)) ? (
                  <p className="text-sm text-gray-600">
                    {task
                      ? `No open times for ${task.course ? courseName(task.course) : task.title} right now.`
                      : 'These times are only for certain courses. Choose a topic to see them.'}
                  </p>
                ) : (
                  <div className="max-h-64 overflow-y-auto space-y-3">
                    {groupByCampusDate(slots.filter((slot) => allows(slot, task))).map((day) => (
                      <div key={day[0].slotId}>
                        <h3 className="text-sm font-semibold text-gray-900 mb-1">{campusDate(day[0].startsAt)}</h3>
                        {day.map((slot) => (
                          <label key={slot.slotId} className="flex flex-wrap items-center gap-x-2 py-1 text-sm text-gray-700">
                            <input
                              type="radio"
                              name="slot"
                              required
                              checked={selected?.slotId === slot.slotId}
                              onChange={() => setSelectedId(slot.slotId)}
                            />
                            <span className="font-medium">{campusTimeRange(slot)}</span>
                            <span>{slot.mode === 'IN_PERSON' ? `${slot.building} ${slot.room}` : 'Online'}</span>
                            <span className="ml-auto text-gray-500">
                              {slot.seatsLeft} {slot.seatsLeft === 1 ? 'seat' : 'seats'} left
                            </span>
                            {slot.coursesOnly && (
                              <span className="w-full pl-5 text-gray-600">Covers {courseNames(slot.courses)}</span>
                            )}
                          </label>
                        ))}
                      </div>
                    ))}
                  </div>
                )
              }
            </Loaded>
          </fieldset>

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
              disabled={book.isPending || !selected || taskGone}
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
