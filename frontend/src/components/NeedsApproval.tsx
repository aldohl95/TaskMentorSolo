import type { ApprovalStatus } from '../api/schemas.ts';
import { CARD } from '../utils/styles';

function NeedsApproval({ to, status }: { to: string; status: ApprovalStatus | undefined }) {
  return (
    <div className={CARD}>
      {status === 'REMOVED'
        ? `You’ve been removed as a mentor, so you can’t ${to}. See My Profile for the reason.`
        : `You can ${to} once an admin has approved you. See My Profile for where that stands.`}
    </div>
  );
}

export default NeedsApproval;
