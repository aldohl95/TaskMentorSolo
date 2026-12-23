import type { OwnMentorProfileResponse } from '../api/schemas.ts';
import { BAD_NOTICE, WARNING_NOTICE } from '../utils/styles';

function ApprovalBanner({ profile }: { profile: OwnMentorProfileResponse | null }) {
  if (profile?.approvalStatus === 'APPROVED') return null;
  if (profile?.approvalStatus === 'REFUSED') {
    return (
      <div className={BAD_NOTICE}>
        <p className="font-bold">Your profile was not approved</p>
        <p className="my-1 whitespace-pre-wrap break-words">{profile.refusalReason}</p>
        <p>Update your profile and send it again.</p>
      </div>
    );
  }
  if (profile?.approvalStatus === 'REMOVED') {
    return (
      <div className={BAD_NOTICE}>
        <p className="font-bold">You’ve been removed as a mentor</p>
        <p className="my-1 whitespace-pre-wrap break-words">{profile.refusalReason}</p>
        <p>Students can’t find or book you. You can still see your bookings.</p>
      </div>
    );
  }
  return (
    <div className={WARNING_NOTICE}>
      {profile
        ? 'Waiting for approval. Students can’t see you yet. You can keep editing your profile.'
        : 'Save your profile to ask an admin for approval.'}
    </div>
  );
}

export default ApprovalBanner;
