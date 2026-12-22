import { useQuery } from '@tanstack/react-query';
import { adminMentorsQuery } from '../api/queries.ts';
import type { AdminMentorResponse, ApprovalStatus, CancelledBookings } from '../api/schemas.ts';
import adminMentorService from '../services/adminMentorService';
import type { ContactList } from '../utils/contactList';
import { courseName } from '../utils/courseName';
import type { Notify } from '../utils/notice';
import { describeStanding } from '../utils/standing';
import ChangeStanding from './ChangeStanding';
import Loaded from './Loaded';
import RemoveMentor from './RemoveMentor';
import RestoreMentor from './RestoreMentor';
import Review from './Review';
import WithdrawCourse from './WithdrawCourse';

const TEXT: Record<ApprovalStatus, { what: string; empty: string }> = {
  WAITING: { what: 'mentors waiting for approval', empty: 'Nobody is waiting for approval.' },
  APPROVED: { what: 'approved mentors', empty: 'No approved mentors yet.' },
  REFUSED: { what: 'refused mentors', empty: 'No refused mentors.' },
  REMOVED: { what: 'removed mentors', empty: 'No removed mentors.' }
};

const ABOUT = [
  ['bio', 'Bio'],
  ['yrsExp', 'Experience'],
  ['industries', 'Industries'],
  ['expertise', 'Expertise']
] as const;

const dateSent = (submittedAt: string) =>
  new Date(submittedAt).toLocaleDateString('en-US', { month: 'short', day: 'numeric', year: 'numeric' });

interface AdminMentorListProps {
  status: ApprovalStatus;
  onNotice: Notify;
  onContact: (list: ContactList) => void;
}

type MentorCardProps = Omit<AdminMentorListProps, 'status'> & { mentor: AdminMentorResponse };

function MentorCard({ mentor, onNotice, onContact }: MentorCardProps) {
  const name = `${mentor.firstName} ${mentor.lastName}`;
  const withdrawable = mentor.courses.filter(({ status }) => status === 'APPROVED' || status === 'DROPPED');
  const contactAbout = (course: string | null) => (cancelledBookings: CancelledBookings) =>
    onContact({ mentorName: name, course, cancelledBookings });
  return (
    <li className="bg-white shadow rounded-lg p-6 space-y-2 text-sm text-gray-700 break-words">
      <h2 className="font-bold text-lg text-gray-900">{name}</h2>
      <p className="font-semibold">{describeStanding(mentor)}</p>
      {mentor.alsoStudent && <p>Also a student</p>}
      <p>
        <a href={`mailto:${mentor.email}`} className="text-indigo-600 underline">{mentor.email}</a>
      </p>
      <p>Sent for approval {dateSent(mentor.submittedAt)}</p>
      {ABOUT.map(([field, label]) =>
        mentor[field] ? (
          <p key={field}><span className="font-semibold">{label}:</span> {mentor[field]}</p>
        ) : null
      )}
      {mentor.refusalReason && (
        <p>
          <span className="font-semibold">
            {mentor.approvalStatus === 'REMOVED' ? 'Reason for removal:' : 'Reason for refusal:'}
          </span>{' '}
          <span>{mentor.refusalReason}</span>
        </p>
      )}
      {mentor.approvalStatus === 'WAITING' && (
        <>
          {mentor.courses.length > 0 && (
            <p>
              <span className="font-semibold">Wants to tutor:</span>{' '}
              <span>{mentor.courses.map(courseName).join(', ')}</span>
            </p>
          )}
          <Review
            what="mentor"
            approvedText={`${name} is approved.`}
            refusedText={`${name} was refused, and will see your reason.`}
            approve={() => adminMentorService.approve(mentor.mentorId, mentor.standing)}
            refuse={(reason) => adminMentorService.refuse(mentor.mentorId, reason)}
            onNotice={onNotice}
          />
        </>
      )}
      {mentor.approvalStatus === 'APPROVED' && (
        <>
          <ChangeStanding key={mentor.standing} mentor={mentor} onNotice={onNotice} />
          {withdrawable.map((course) => (
            <div key={course.courseId} className="space-y-2">
              {course.status === 'DROPPED' && <p>{name} dropped {courseName(course)} but kept its bookings.</p>}
              <WithdrawCourse course={course} onNotice={onNotice} onCancelled={contactAbout(courseName(course))} />
            </div>
          ))}
          <RemoveMentor mentor={mentor} onNotice={onNotice} onCancelled={contactAbout(null)} />
        </>
      )}
      {mentor.approvalStatus === 'REMOVED' && <RestoreMentor mentor={mentor} onNotice={onNotice} />}
    </li>
  );
}

function AdminMentorList({ status, onNotice, onContact }: AdminMentorListProps) {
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
              <MentorCard key={mentor.mentorId} mentor={mentor} onNotice={onNotice} onContact={onContact} />
            ))}
          </ul>
        )
      }
    </Loaded>
  );
}

export default AdminMentorList;
