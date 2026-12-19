import { useState } from 'react';
import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { AdminMentorResponse, RemovedMentorResponse } from '../api/schemas.ts';
import adminMentorService from '../services/adminMentorService';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import ReasonForm from './ReasonForm';

interface RemoveMentorProps {
  mentor: AdminMentorResponse;
  onNotice: Notify;
  onRemoved: (removed: RemovedMentorResponse) => void;
}

function RemoveMentor({ mentor, onNotice, onRemoved }: RemoveMentorProps) {
  const [removing, setRemoving] = useState(false);
  const [reason, setReason] = useState('');
  const remove = useSave((why: string) => adminMentorService.remove(mentor.mentorId, why), [KEYS.adminMentors]);

  const handleRemove = () =>
    withNotice(onNotice, 'Failed to remove this mentor', async () => {
      const removed = await remove.mutateAsync(reason.trim());
      onRemoved(removed);
      const next = removed.cancelledBookings.length
        ? 'Contact the students listed here.'
        : 'No students had upcoming bookings.';
      return `${mentor.firstName} ${mentor.lastName} was removed. ${next}`;
    });

  if (!removing) {
    return (
      <button
        type="button"
        onClick={() => setRemoving(true)}
        className="px-4 py-2 border border-red-300 text-red-700 rounded-md hover:bg-red-50"
      >
        Remove
      </button>
    );
  }

  return (
    <div className="pt-2">
      <p>
        All of this mentor’s upcoming sessions will be cancelled. The mentor will read your exact reason. Students won’t
        see it, only “No longer available”.
      </p>
      <ReasonForm
        reason={reason}
        submitLabel="Remove mentor"
        saving={remove.isPending}
        onChange={setReason}
        onBack={() => setRemoving(false)}
        onSubmit={handleRemove}
      />
    </div>
  );
}

export default RemoveMentor;
