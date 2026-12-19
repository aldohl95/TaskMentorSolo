import type { ApprovalStatus } from '../api/schemas.ts';

function NeedsApproval({ to, status }: { to: string; status: ApprovalStatus | undefined }) {
  return (
    <div className="bg-white shadow rounded-lg p-6 text-gray-700">
      {status === 'REMOVED'
        ? `You’ve been removed as a mentor, so you can’t ${to}. See My Profile for the reason.`
        : `You can ${to} once an admin has approved you. See My Profile for where that stands.`}
    </div>
  );
}

export default NeedsApproval;
