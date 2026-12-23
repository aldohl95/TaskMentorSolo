import { useState } from 'react';
import type { CourseTag, SlotResponse } from '../api/schemas.ts';
import { campusTimeRange } from '../utils/campusTime';
import { sessionEdges } from '../utils/clockTime';
import { courseNames } from '../utils/courseName';
import type { Notify } from '../utils/notice';
import ChangeCourses from './ChangeCourses';
import EndHours from './EndHours';
import MoveSessions from './MoveSessions';
import ShortenHours from './ShortenHours';

interface SlotRowProps {
  slot: SlotResponse;
  courses: CourseTag[];
  onNotice: Notify;
  onCancel: () => void;
}

const spaced = (code: string) => `${code.slice(0, 4)} ${code.slice(4)}`;

function SlotRow({ slot, courses, onNotice, onCancel }: SlotRowProps) {
  const [panel, setPanel] = useState<'courses' | 'shorten' | 'move' | 'end' | null>(null);
  const open = slot.status === 'OPEN';
  const paused = slot.coursesOnly && slot.courses.length === 0;
  const started = Date.now() >= Date.parse(slot.startsAt);
  const canChange = open && slot.capacity > 1 && (courses.length > 0 || slot.coursesOnly);
  const canShorten = open && sessionEdges(slot.weeklyHours).length > 2;
  const close = () => setPanel(null);

  return (
    <li className="px-4 py-2 flex flex-wrap justify-between gap-x-4 text-sm text-gray-700">
      <span className="font-medium">{campusTimeRange(slot)}</span>
      <span>{slot.mode === 'IN_PERSON' ? `${slot.building} ${slot.room}` : 'Online'}</span>
      {open ? (
        <span className="flex gap-4">
          {!slot.dropIn && <span>{slot.bookedCount} of {slot.capacity} booked</span>}
          {panel === null && !started && (
            <>
              {canChange && (
                <button onClick={() => setPanel('courses')} className="text-indigo-700 underline hover:text-indigo-800">
                  Change courses
                </button>
              )}
              {canShorten && (
                <button onClick={() => setPanel('shorten')} className="text-indigo-700 underline hover:text-indigo-800">
                  Shorten hours
                </button>
              )}
              <button onClick={() => setPanel('move')} className="text-indigo-700 underline hover:text-indigo-800">
                Move
              </button>
              <button onClick={() => setPanel('end')} className="text-red-700 underline hover:text-red-800">
                End these hours from here
              </button>
            </>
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
      {canChange && panel === 'courses' && (
        <ChangeCourses slot={slot} courses={courses} onNotice={onNotice} onClose={close} />
      )}
      {open && panel === 'shorten' && <ShortenHours slot={slot} onNotice={onNotice} onClose={close} />}
      {open && panel === 'move' && <MoveSessions slot={slot} onNotice={onNotice} onClose={close} />}
      {open && panel === 'end' && <EndHours slot={slot} onNotice={onNotice} onClose={close} />}
    </li>
  );
}

export default SlotRow;
