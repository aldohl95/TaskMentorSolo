import { useState, type FormEvent } from 'react';
import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { OwnCourseResponse } from '../api/schemas.ts';
import courseService from '../services/courseService';
import { courseName } from '../utils/courseName';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Field from './Field';

const bookings = (count: number) => `${count} booking${count === 1 ? '' : 's'}`;

function DropCourse({ course, onNotice }: { course: OwnCourseResponse; onNotice: Notify }) {
  const [dropping, setDropping] = useState(false);
  const [wantsCancel, setWantsCancel] = useState(false);
  const [reason, setReason] = useState('');
  const name = courseName(course);
  const booked = course.upcomingBookings;
  const cancelling = booked > 0 && wantsCancel;
  const drop = useSave(
    () =>
      courseService.drop(course.courseId, {
        keepBookings: booked > 0 && !cancelling,
        cancelReason: cancelling ? reason.trim() : null
      }),
    [KEYS.courses, KEYS.mentorProfile, KEYS.bookings, KEYS.slots]
  );

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to drop this course', async () => {
      const { cancelledBookings, keptBookings } = await drop.mutateAsync(undefined);
      return [
        `You dropped ${name}.`,
        cancelledBookings > 0 && `${bookings(cancelledBookings)} ${cancelledBookings === 1 ? 'was' : 'were'} cancelled.`,
        keptBookings > 0 && `${bookings(keptBookings)} ${keptBookings === 1 ? 'goes' : 'go'} ahead as planned.`
      ]
        .filter(Boolean)
        .join(' ');
    });
  };

  if (!dropping) {
    return (
      <button type="button" onClick={() => setDropping(true)} className="px-4 py-2 border border-red-300 text-red-700 rounded-md hover:bg-red-50 disabled:opacity-50">
        Drop course
      </button>
    );
  }

  return (
    <form onSubmit={handleSubmit} className="space-y-2 pt-2">
      <p>Students won’t be able to book you for {name}. You can ask for it again later.</p>
      {booked > 0 && (
        <fieldset className="space-y-1">
          <legend className="font-semibold">You have {bookings(booked)} coming up for it.</legend>
          <label className="flex items-center gap-2">
            <input type="radio" name={`drop-${course.courseId}`} checked={!cancelling} onChange={() => setWantsCancel(false)} />
            <span>Keep them, and only stop new ones</span>
          </label>
          <label className="flex items-center gap-2">
            <input type="radio" name={`drop-${course.courseId}`} checked={cancelling} onChange={() => setWantsCancel(true)} />
            <span>Cancel them, except any starting too soon to cancel</span>
          </label>
        </fieldset>
      )}
      {cancelling && (
        <Field label="Reason (your students will read this) *">
          <textarea
            rows={3}
            required
            maxLength={500}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            className={INPUT_CLASS}
          />
        </Field>
      )}
      <div className="flex gap-2">
        <button type="button" onClick={() => setDropping(false)} className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300">
          Back
        </button>
        <button
          type="submit"
          disabled={drop.isPending}
          className="px-4 py-2 bg-red-600 text-white rounded-md hover:bg-red-700 disabled:opacity-50"
        >
          Drop {name}
        </button>
      </div>
    </form>
  );
}

export default DropCourse;
