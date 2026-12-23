import { useQuery } from '@tanstack/react-query';
import { Activity, useState } from 'react';
import { adminMentorsQuery } from '../api/queries.ts';
import type { ApprovalStatus } from '../api/schemas.ts';
import type { ContactList } from '../utils/contactList';
import type { Notify } from '../utils/notice';
import { CHIP, PAGE_TITLE } from '../utils/styles';
import AdminMentorList from './AdminMentorList';

const FILTERS: { status: ApprovalStatus; label: string }[] = [
  { status: 'WAITING', label: 'Waiting' },
  { status: 'APPROVED', label: 'Approved' },
  { status: 'REFUSED', label: 'Refused' },
  { status: 'REMOVED', label: 'Removed' }
];

interface AdminMentorsPageProps {
  onNotice: Notify;
  onContact: (list: ContactList) => void;
}

function AdminMentorsPage({ onNotice, onContact }: AdminMentorsPageProps) {
  const [chosen, setChosen] = useState<ApprovalStatus>('WAITING');

  const waiting = useQuery(adminMentorsQuery('WAITING'));
  const count = waiting.data?.length ?? 0;
  const waitingNote = waiting.isError ? ' (count didn’t load)' : count > 0 ? ` (${count})` : '';

  const choose = (status: ApprovalStatus) => {
    onNotice(null);
    setChosen(status);
  };

  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>Mentors</h1>
      <div role="group" aria-label="Show" className="flex flex-wrap gap-2.5">
        {FILTERS.map(({ status, label }) => (
          <button key={status} type="button" aria-pressed={chosen === status} onClick={() => choose(status)} className={CHIP}>
            {label}{status === 'WAITING' && waitingNote}
          </button>
        ))}
      </div>
      {FILTERS.map(({ status }) => (
        <Activity key={status} mode={chosen === status ? 'visible' : 'hidden'}>
          <AdminMentorList status={status} onNotice={onNotice} onContact={onContact} />
        </Activity>
      ))}
    </div>
  );
}

export default AdminMentorsPage;
