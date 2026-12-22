import { useState } from 'react';
import type { CourseTag, SlotResponse } from '../api/schemas.ts';
import { campusTimeRange } from '../utils/campusTime';
import { courseNames } from '../utils/courseName';
import type { Notify } from '../utils/notice';
import ChangeCourses from './ChangeCourses';

interface SlotRowProps {
  slot: SlotResponse;
  courses: CourseTag[];
  onNotice: Notify;
  onCancel: () => void;
}

const spaced = (code: string) => `${code.slice(0, 4)} ${code.slice(4)}`;

function SlotRow({ slot, courses, onNotice, onCancel }: SlotRowProps) {
  const [changing, setChanging] = useState(false);
  const open = slot.status === 'OPEN';
  const paused = slot.coursesOnly && slot.courses.length === 0;
  const started = Date.now() >= Date.parse(slot.startsAt);
  const canChange = open && slot.capacity > 1 && (courses.length > 0 || slot.coursesOnly);

  return (
    <li className="px-4 py-2 flex flex-wrap justify-between gap-x-4 text-sm text-gray-700">
      <span className="font-medium">{campusTimeRange(slot)}</span>
      <span>{slot.mode === 'IN_PERSON' ? `${slot.building} ${slot.room}` : 'Online'}</span>
      {open ? (
        <span className="flex gap-4">
          {!slot.dropIn && <span>{slot.bookedCount} of {slot.capacity} booked</span>}
          {canChange && !changing && !started && (
            <button onClick={() => setChanging(true)} className="text-indigo-700 underline hover:text-indigo-800">
              Change courses
            </button>
          )}
          <button onClick={onCancel} className="text-red-700 underline hover:text-red-800">
            Cancel session
          </button>
        </span>
      ) : (
        <span className="text-gray-500">Cancelled</span>
      )}
      {open && slot.checkInCode && !paused && (
        <span className="w-full text-gray-700">
          <span className="font-medium">Drop-in. Check-in code: {spaced(slot.checkInCode)}</span>{' '}
          <a href={`/check-in/${slot.checkInCode}`} className="text-indigo-700 underline break-all">
            {`${window.location.origin}/check-in/${slot.checkInCode}`}
          </a>
        </span>
      )}
      {open && slot.coursesOnly && (
        <span className={`w-full ${slot.courses.length > 0 ? 'text-gray-600' : 'text-yellow-800'}`}>
          {slot.courses.length > 0
            ? `Only ${courseNames(slot.courses)}`
            : `No courses listed, so students can’t ${slot.dropIn ? 'check in' : 'book this'}`}
        </span>
      )}
      {canChange && changing && (
        <ChangeCourses slot={slot} courses={courses} onNotice={onNotice} onClose={() => setChanging(false)} />
      )}
    </li>
  );
}

export default SlotRow;
