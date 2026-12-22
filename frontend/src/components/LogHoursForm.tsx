import { useState, type FormEvent } from 'react';
import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { BookingId, LoggableSessionResponse, LogHoursRequest } from '../api/schemas.ts';
import hoursService from '../services/hoursService';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Field from './Field';

interface LogHoursFormProps {
  session: LoggableSessionResponse;
  onNotice: Notify;
  onDone: () => void;
  onCancel?: () => void;
}

function LogHoursForm({ session, onNotice, onDone, onCancel }: LogHoursFormProps) {
  const { slotId, log } = session;
  const [minutes, setMinutes] = useState(String(log?.minutes ?? session.lengthMinutes));
  const [present, setPresent] = useState<BookingId[]>(
    () => log?.attendees.flatMap((attendee) => (attendee.bookingId === null ? [] : [attendee.bookingId])) ?? []
  );
  const [walkIns, setWalkIns] = useState(log && log.walkIns > 0 ? String(log.walkIns) : '');
  const save = useSave(
    (request: LogHoursRequest) => (log ? hoursService.change(slotId, request) : hoursService.log(slotId, request)),
    [KEYS.hours]
  );

  const toggle = (bookingId: BookingId) =>
    setPresent((marked) => (marked.includes(bookingId) ? marked.filter((id) => id !== bookingId) : [...marked, bookingId]));

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to save the log', async () => {
      await save.mutateAsync({ minutes: Number(minutes), presentBookingIds: present, walkIns: Number(walkIns || 0) });
      onDone();
      return log ? 'Log changed.' : 'Hours logged.';
    });
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-3 pt-2">
      <Field label="Minutes *">
        <input
          type="number"
          required
          min={1}
          max={session.lengthMinutes}
          value={minutes}
          onChange={(e) => setMinutes(e.target.value)}
          className={INPUT_CLASS}
        />
      </Field>
      {session.dropIn && session.checkIns.length > 0 && (
        <p className="text-sm text-gray-700">
          Checked in: {session.checkIns.map((checkIn) => checkIn.studentName).join(', ')}
        </p>
      )}
      {session.dropIn ? (
        <Field label="Walk-ins who didn't check in">
          <input
            type="number"
            min={0}
            value={walkIns}
            onChange={(e) => setWalkIns(e.target.value)}
            className={INPUT_CLASS}
          />
        </Field>
      ) : (
        <fieldset className="space-y-1 text-sm text-gray-700">
          <legend className="font-medium mb-1">Who came</legend>
          {session.students.map(({ bookingId, studentName }) => (
            <label key={bookingId} className="flex items-center gap-2">
              <input type="checkbox" checked={present.includes(bookingId)} onChange={() => toggle(bookingId)} />
              {studentName} came
            </label>
          ))}
        </fieldset>
      )}
      <div className="flex gap-2">
        {onCancel && (
          <button
            type="button"
            onClick={onCancel}
            className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300"
          >
            Back
          </button>
        )}
        <button
          type="submit"
          disabled={save.isPending}
          className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
        >
          Save log
        </button>
      </div>
    </form>
  );
}

export default LogHoursForm;
