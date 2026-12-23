import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { KEYS, mentorToBookQuery, openTimesQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import bookingService from '../services/bookingService';
import getErrorMessage from '../utils/errorMessage';
import { campusDate, campusTimeRange, groupByCampusDate } from '../utils/campusTime';
import { canStillCancel, placeOf } from '../utils/bookings';
import { courseName, courseNames } from '../utils/courseName';
import type { MentorProfileResponse, OpenSlotResponse, SlotId, SubjectId, TaskResponse } from '../api/schemas.ts';
import { INPUT_CLASS } from '../utils/inputClass';
import { BAD_NOTICE, MAIN_BUTTON, TALL_QUIET_BUTTON, WARNING_NOTICE } from '../utils/styles';
import { hasStarted } from '../utils/tutorTimes';
import useNow from '../utils/useNow';
import useReloadWhenPassed from '../utils/useReloadWhenPassed';
import Dialog from './Dialog';
import DropInHours from './DropInHours';
import Field from './Field';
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
  const now = useNow();
  const openTimes = useQuery(openTimesQuery(mentor.mentorId));
  useReloadWhenPassed(openTimes.data?.map(({ startsAt }) => startsAt) ?? [], now, openTimes.refetch);
  const upcoming = openTimes.data?.filter((slot) => !hasStarted(slot, now));
  const book = useSave(bookingService.createBooking, [KEYS.bookings, KEYS.slots, KEYS.mentorToBook, KEYS.tutored]);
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
  const selected = upcoming?.find((slot) => slot.slotId === selectedId && allows(slot, task));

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
    <Dialog title={`Book Session with ${mentor.firstName}`} busy={book.isPending} onClose={onClose}>
      <p className="text-mauve mb-5">
        All times are campus time. Times that clash with your other sessions aren&apos;t shown.
      </p>
      {error && <div role="alert" className={`mb-5 ${BAD_NOTICE}`}>{error}</div>}

      <form onSubmit={handleSubmit} className="space-y-5">
        {(tasks.length > 0 || taskGone) && (
          <Field label="What do you need help with?">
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
          </Field>
        )}
        {taskGone && (
          <div role="alert" className={WARNING_NOTICE}>
            {mentor.firstName} no longer offers “{task.title}”. Choose something else, or no specific topic.
          </div>
        )}

        <fieldset>
          <legend className="font-semibold mb-1.5">Open times</legend>
          <Loaded query={{ data: upcoming, isError: openTimes.isError, refetch: openTimes.refetch }} what="open times">
            {(slots) =>
              slots.length === 0 ? (
                <p className="text-mauve">No open times right now.</p>
              ) : !slots.some((slot) => allows(slot, task)) ? (
                <p className="text-mauve">
                  {task
                    ? `No open times for ${task.course ? courseName(task.course) : task.title} right now.`
                    : 'These times are only for certain courses. Choose a topic to see them.'}
                </p>
              ) : (
                <div className="space-y-4">
                  {!task && slots.some((slot) => !allows(slot, task)) && (
                    <p className="text-mauve">Some times are only for certain courses. Choose a topic to see them.</p>
                  )}
                  {groupByCampusDate(slots.filter((slot) => allows(slot, task))).map((day) => (
                    <div key={day[0].slotId} className="space-y-2">
                      <h3 className="font-semibold">{campusDate(day[0].startsAt)}</h3>
                      {day.map((slot) => (
                        <label
                          key={slot.slotId}
                          className="flex flex-wrap items-center gap-x-3 min-h-14 px-4 py-2.5 rounded-2xl border-[1.5px] border-line cursor-pointer hover:border-plum has-checked:border-plum has-checked:bg-lilac"
                        >
                          <input
                            type="radio"
                            name="slot"
                            required
                            checked={selected?.slotId === slot.slotId}
                            onChange={() => setSelectedId(slot.slotId)}
                            className="size-4.5"
                          />
                          <span className="font-semibold">{campusTimeRange(slot)}</span>
                          <span>{placeOf(slot)}</span>
                          <span className="ml-auto text-mauve">
                            {slot.seatsLeft} {slot.seatsLeft === 1 ? 'seat' : 'seats'} left
                          </span>
                          {slot.coursesOnly && (
                            <span className="w-full pl-7.5 text-mauve">Covers {courseNames(slot.courses)}</span>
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

        <DropInHours mentorId={mentor.mentorId} />

        <Field label="Message (optional)">
          <textarea
            rows={3}
            maxLength={1000}
            value={studentMsg}
            onChange={(e) => setStudentMsg(e.target.value)}
            placeholder="Tell the mentor what you need help with..."
            className={INPUT_CLASS}
          />
        </Field>

        {selected && !canStillCancel(selected) && (
          <div role="alert" className={WARNING_NOTICE}>
            This session starts soon, so you won&apos;t be able to cancel it.
          </div>
        )}

        <div className="flex flex-wrap justify-end gap-3">
          <button type="button" onClick={onClose} disabled={book.isPending} className={TALL_QUIET_BUTTON}>Close</button>
          <button type="submit" disabled={book.isPending || !selected || taskGone} className={MAIN_BUTTON}>
            {book.isPending ? 'Booking...' : 'Book'}
          </button>
        </div>
      </form>
    </Dialog>
  );
}

export default BookSessionDialog;
