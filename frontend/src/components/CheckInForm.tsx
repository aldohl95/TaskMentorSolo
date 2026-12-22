import { useState, type FormEvent } from 'react';
import useSave from '../api/useSave.ts';
import checkInService from '../services/checkInService';
import { campusTimeRange } from '../utils/campusTime';
import type { Notify } from '../utils/notice';
import { forgetCheckInCode, pendingCheckInCode } from '../utils/pendingCheckIn';
import { INPUT_CLASS } from '../utils/inputClass';
import withNotice from '../utils/withNotice';
import Field from './Field';

function CheckInForm({ onNotice }: { onNotice: Notify }) {
  const [code, setCode] = useState(() => pendingCheckInCode() ?? '');
  const checkIn = useSave(checkInService.checkIn, []);

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to check in', async () => {
      const { mentorName, startsAt, endsAt } = await checkIn.mutateAsync(code);
      forgetCheckInCode();
      setCode('');
      return `You're checked in to ${mentorName}'s session, ${campusTimeRange({ startsAt, endsAt })}.`;
    });
  };

  return (
    <form onSubmit={handleSubmit} className="flex flex-wrap items-end gap-2 mb-6">
      <div className="flex-1 min-w-48">
        <Field label="Check-in code">
          <input
            required
            maxLength={12}
            value={code}
            onChange={(e) => setCode(e.target.value)}
            placeholder="At a drop-in? Enter the code your tutor shows"
            className={INPUT_CLASS}
          />
        </Field>
      </div>
      <button
        type="submit"
        disabled={checkIn.isPending}
        className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
      >
        Check in
      </button>
    </form>
  );
}

export default CheckInForm;
