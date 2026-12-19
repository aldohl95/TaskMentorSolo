import { useQuery } from '@tanstack/react-query';
import { adminMentorsQuery } from '../api/queries.ts';
import type { AdminMentorResponse, ApprovalStatus } from '../api/schemas.ts';
import type { Notify } from '../utils/notice';
import { describeStanding } from '../utils/standing';
import ChangeStanding from './ChangeStanding';
import Loaded from './Loaded';
import ReviewMentor from './ReviewMentor';

const TEXT: Record<ApprovalStatus, { what: string; empty: string }> = {
  WAITING: { what: 'mentors waiting for approval', empty: 'Nobody is waiting for approval.' },
  APPROVED: { what: 'approved mentors', empty: 'No approved mentors yet.' },
  REFUSED: { what: 'refused mentors', empty: 'No refused mentors.' }
};

const ABOUT = [
  ['bio', 'Bio'],
  ['yrsExp', 'Experience'],
  ['industries', 'Industries'],
  ['expertise', 'Expertise'],
  ['refusalReason', 'Reason for refusal']
] as const;

const dateSent = (submittedAt: string) =>
  new Date(submittedAt).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });

interface AdminMentorListProps {
  status: ApprovalStatus;
  onNotice: Notify;
}

function MentorCard({ mentor, onNotice }: { mentor: AdminMentorResponse; onNotice: Notify }) {
  return (
    <li className="bg-white shadow rounded-lg p-6 space-y-2 text-sm text-gray-700 break-words">
      <h2 className="font-bold text-lg text-gray-900">{mentor.firstName} {mentor.lastName}</h2>
      <p className="font-semibold">{describeStanding(mentor)}</p>
      <p>
        <a href={`mailto:${mentor.email}`} className="text-indigo-600 underline">{mentor.email}</a>
      </p>
      <p>Sent for approval {dateSent(mentor.submittedAt)}</p>
      {ABOUT.map(([field, label]) =>
        mentor[field] ? (
          <p key={field}><span className="font-semibold">{label}:</span> {mentor[field]}</p>
        ) : null
      )}
      {mentor.approvalStatus === 'WAITING' && <ReviewMentor mentor={mentor} onNotice={onNotice} />}
      {mentor.approvalStatus === 'APPROVED' && (
        <ChangeStanding key={mentor.standing} mentor={mentor} onNotice={onNotice} />
      )}
    </li>
  );
}

function AdminMentorList({ status, onNotice }: AdminMentorListProps) {
  const mentors = useQuery(adminMentorsQuery(status));
  const { what, empty } = TEXT[status];
  return (
    <Loaded query={mentors} what={what}>
      {(loaded) =>
        loaded.length === 0 ? (
          <p className="text-gray-600">{empty}</p>
        ) : (
          <ul className="space-y-4">
            {loaded.map((mentor) => (
              <MentorCard key={mentor.mentorId} mentor={mentor} onNotice={onNotice} />
            ))}
          </ul>
        )
      }
    </Loaded>
  );
}

export default AdminMentorList;
