import { useState, type FormEvent } from 'react';
import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { AdminMentorResponse } from '../api/schemas.ts';
import adminMentorService from '../services/adminMentorService';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Field from './Field';

function ReviewMentor({ mentor, onNotice }: { mentor: AdminMentorResponse; onNotice: Notify }) {
  const [refusing, setRefusing] = useState(false);
  const [reason, setReason] = useState('');
  const approve = useSave(() => adminMentorService.approve(mentor.mentorId, mentor.standing), [KEYS.adminMentors]);
  const refuse = useSave((why: string) => adminMentorService.refuse(mentor.mentorId, why), [KEYS.adminMentors]);
  const name = `${mentor.firstName} ${mentor.lastName}`;
  const saving = approve.isPending || refuse.isPending;

  const handleApprove = () =>
    withNotice(onNotice, 'Failed to approve this mentor', async () => {
      await approve.mutateAsync(undefined);
      return `${name} is approved.`;
    });

  const handleRefuse = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to refuse this mentor', async () => {
      await refuse.mutateAsync(reason.trim());
      return `${name} was refused, and will see your reason.`;
    });
  };

  if (refusing) {
    return (
      <form onSubmit={handleRefuse} className="space-y-2 pt-2">
        <Field label="Reason (the mentor will read this) *">
          <textarea
            rows={3}
            required
            maxLength={500}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            className={INPUT_CLASS}
          />
        </Field>
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setRefusing(false)}
            className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300"
          >
            Back
          </button>
          <button
            type="submit"
            disabled={saving}
            className="px-4 py-2 bg-red-600 text-white rounded-md hover:bg-red-700 disabled:opacity-50"
          >
            Send refusal
          </button>
        </div>
      </form>
    );
  }

  return (
    <div className="flex gap-2 pt-2">
      <button
        type="button"
        disabled={saving}
        onClick={handleApprove}
        className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
      >
        Approve
      </button>
      <button
        type="button"
        disabled={saving}
        onClick={() => setRefusing(true)}
        className="px-4 py-2 border border-red-300 text-red-700 rounded-md hover:bg-red-50 disabled:opacity-50"
      >
        Refuse
      </button>
    </div>
  );
}

export default ReviewMentor;
