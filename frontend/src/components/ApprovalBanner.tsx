import type { OwnMentorProfileResponse } from '../api/schemas.ts';

function ApprovalBanner({ profile }: { profile: OwnMentorProfileResponse | null }) {
  if (profile?.approvalStatus === 'APPROVED') return null;
  if (profile?.approvalStatus === 'REFUSED') {
    return (
      <div className="mb-6 p-4 rounded bg-red-50 text-red-800">
        <p className="font-semibold">Your profile was not approved</p>
        <p className="my-1 whitespace-pre-wrap break-words">{profile.refusalReason}</p>
        <p>Update your profile below and send it again.</p>
      </div>
    );
  }
  if (profile?.approvalStatus === 'REMOVED') {
    return (
      <div className="p-4 rounded bg-red-50 text-red-800">
        <p className="font-semibold">You’ve been removed as a mentor</p>
        <p className="my-1 whitespace-pre-wrap break-words">{profile.refusalReason}</p>
        <p>Students can’t find or book you. You can still see your bookings.</p>
      </div>
    );
  }
  return (
    <div className="mb-6 p-4 rounded bg-yellow-50 text-yellow-900">
      {profile
        ? 'Waiting for approval. Students can’t see you yet. You can keep editing your profile.'
        : 'Save your profile to ask an admin for approval.'}
    </div>
  );
}

export default ApprovalBanner;
