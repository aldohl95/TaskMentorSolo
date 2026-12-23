import { useState } from 'react';
import type { QueryKey } from '@tanstack/react-query';
import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import ReasonForm from './ReasonForm';
import { DANGER_BUTTON, MAIN_BUTTON } from '../utils/styles';

interface ReviewProps {
  what: string;
  approvedText: string;
  refusedText: string;
  approve: () => Promise<unknown>;
  refuse: (reason: string) => Promise<unknown>;
  onNotice: Notify;
  labels?: { approve: string; refuse: string; send: string; reason?: string };
  affects?: QueryKey[];
}

const AFFECTED = [KEYS.adminMentors, KEYS.adminCourses];

const LABELS = { approve: 'Approve', refuse: 'Refuse', send: 'Send refusal' };

function Review({ what, approvedText, refusedText, approve, refuse, onNotice, labels = LABELS, affects = AFFECTED }: ReviewProps) {
  const [refusing, setRefusing] = useState(false);
  const [reason, setReason] = useState('');
  const approval = useSave(approve, affects);
  const refusal = useSave(refuse, affects);
  const saving = approval.isPending || refusal.isPending;

  const handleApprove = () =>
    withNotice(onNotice, `Failed to approve this ${what}`, async () => {
      await approval.mutateAsync(undefined);
      return approvedText;
    });

  const handleRefuse = () =>
    withNotice(onNotice, `Failed to refuse this ${what}`, async () => {
      await refusal.mutateAsync(reason.trim());
      return refusedText;
    });

  if (refusing) {
    return (
      <ReasonForm
        label={labels.reason}
        reason={reason}
        submitLabel={labels.send}
        saving={saving}
        onChange={setReason}
        onBack={() => setRefusing(false)}
        onSubmit={handleRefuse}
      />
    );
  }

  return (
    <div className="flex flex-wrap items-center gap-2.5">
      <button
        type="button"
        disabled={saving}
        onClick={handleApprove}
        className={MAIN_BUTTON}
      >
        {labels.approve}
      </button>
      <button
        type="button"
        disabled={saving}
        onClick={() => setRefusing(true)}
        className={DANGER_BUTTON}
      >
        {labels.refuse}
      </button>
    </div>
  );
}

export default Review;
