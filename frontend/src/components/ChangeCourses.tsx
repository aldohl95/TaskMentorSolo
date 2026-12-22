import { useQuery } from '@tanstack/react-query';
import { isAxiosError } from 'axios';
import { useState, type FormEvent } from 'react';
import { KEYS, uncoveredBookingsQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import { SESSION_SCOPES, type CourseId, type CourseTag, type SessionScope, type SlotResponse } from '../api/schemas.ts';
import availabilityService from '../services/availabilityService';
import { bookingOutcome, count } from '../utils/bookingOutcome';
import { stillApproved } from '../utils/courseName';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Field from './Field';
import KeepOrCancel from './KeepOrCancel';
import Loaded from './Loaded';
import TopicChoice from './TopicChoice';

const SCOPES: Record<SessionScope, string> = {
  SESSION: 'This session only',
  DAY: 'Every session that day from the same weekly hours',
  LATER: 'This and all later sessions from the same weekly hours'
};

interface ChangeCoursesProps {
  slot: SlotResponse;
  courses: CourseTag[];
  onNotice: Notify;
  onClose: () => void;
}

function ChangeCourses({ slot, courses, onNotice, onClose }: ChangeCoursesProps) {
  const [scope, setScope] = useState<SessionScope>('SESSION');
  const [picked, setPicked] = useState<CourseId[] | null>(
    slot.coursesOnly ? slot.courses.map(({ courseId }) => courseId) : null
  );
  const [wantsCancel, setWantsCancel] = useState(false);
  const [reason, setReason] = useState('');
  const chosen = picked && stillApproved(picked, courses);
  const limiting = chosen !== null && chosen.length > 0;
  const uncovered = useQuery({ ...uncoveredBookingsQuery(slot.slotId, scope, chosen ?? []), enabled: limiting });
  const refused = isAxiosError(uncovered.error) && uncovered.error.response?.status === 409;
  const affected = limiting ? (uncovered.data?.bookingIds ?? []) : [];
  const cancelling = affected.length > 0 && wantsCancel;
  const ready = chosen === null || (limiting && uncovered.isSuccess && !uncovered.isFetching);
  const handleScope = (next: SessionScope) => {
    setScope(next);
    setWantsCancel(false);
  };

  const handleCourses = (next: CourseId[] | null) => {
    setPicked(next);
    setWantsCancel(false);
  };

  const change = useSave(
    () =>
      availabilityService.changeTopics(slot.slotId, {
        scope,
        courseIds: chosen,
        seenBookingIds: affected,
        cancelReason: cancelling ? reason.trim() : null
      }),
    [KEYS.slots, KEYS.bookings, KEYS.courses, KEYS.mentorProfile]
  );

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to change the courses', async () => {
      const result = await change.mutateAsync(undefined);
      onClose();
      return [`${count(result.changedSessions, 'session')} changed.`, ...bookingOutcome(result)].join(' ');
    });
  };

  return (
    <form onSubmit={handleSubmit} className="w-full space-y-3 py-3">
      <Field label="Change">
        <select
          value={scope}
          onChange={(e) => handleScope(SESSION_SCOPES.find((option) => option === e.target.value) ?? 'SESSION')}
          className={INPUT_CLASS}
        >
          {SESSION_SCOPES.map((option) => (
            <option key={option} value={option}>{SCOPES[option]}</option>
          ))}
        </select>
      </Field>
      {scope !== 'SESSION' && (
        <p className="p-3 rounded bg-yellow-50 text-yellow-900">
          This replaces any courses you listed for those sessions, including special weeks.
        </p>
      )}
      <TopicChoice
        name={`topics-${slot.slotId}`}
        courses={courses}
        chosen={chosen}
        onChoose={handleCourses}
        coursesRequired={slot.dropIn}
      />
      {limiting && refused && (
        <p role="alert" className="p-3 rounded bg-red-50 text-red-800">{getErrorMessage(uncovered.error)}</p>
      )}
      {limiting && !refused && (
        <Loaded query={uncovered} what="the affected bookings">
          {({ bookingIds, tooSoonToCancel }) =>
            bookingIds.length > 0 && (
              <KeepOrCancel
                name={`uncovered-${slot.slotId}`}
                question={`${count(bookingIds.length, 'booking')} ${bookingIds.length === 1 ? 'isn’t' : 'aren’t'} for these courses.`}
                except={tooSoonToCancel > 0 ? `${tooSoonToCancel} starting too soon to cancel` : undefined}
                cancelling={cancelling}
                onChoose={setWantsCancel}
                reason={reason}
                onReason={setReason}
              />
            )
          }
        </Loaded>
      )}
      <div className="flex gap-2">
        <button type="button" onClick={onClose} className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300">
          Back
        </button>
        <button
          type="submit"
          disabled={!ready || change.isPending}
          className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
        >
          Save courses
        </button>
      </div>
    </form>
  );
}

export default ChangeCourses;
