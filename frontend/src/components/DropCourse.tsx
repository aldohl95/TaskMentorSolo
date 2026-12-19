import { useState, type FormEvent } from 'react';
import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { OwnCourseResponse } from '../api/schemas.ts';
import courseService from '../services/courseService';
import { bookingOutcome, count } from '../utils/bookingOutcome';
import { courseName } from '../utils/courseName';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import KeepOrCancel from './KeepOrCancel';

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
      return [`You dropped ${name}.`, ...bookingOutcome(await drop.mutateAsync(undefined))].join(' ');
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
        <KeepOrCancel
          name={`drop-${course.courseId}`}
          question={`You have ${count(booked, 'booking')} coming up for it.`}
          except="any starting too soon to cancel"
          cancelling={cancelling}
          onChoose={setWantsCancel}
          reason={reason}
          onReason={setReason}
        />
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
