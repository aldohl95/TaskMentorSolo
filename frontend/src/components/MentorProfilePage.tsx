import { useQuery } from '@tanstack/react-query';
import { mentorProfileQuery } from '../api/queries.ts';
import useAuth from '../auth/useAuth';
import type { Notify } from '../utils/notice';
import { describeStanding } from '../utils/standing';
import { CARD, LINK, PAGE_TITLE } from '../utils/styles';
import Avatar from './Avatar';
import LogoutButton from './LogoutButton';
import MentorProfileTab from './MentorProfileTab';

function MentorProfilePage({ onNotice }: { onNotice: Notify }) {
  const { user } = useAuth();
  const { data } = useQuery(mentorProfileQuery);
  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>My Profile</h1>
      <div className="grid lg:grid-cols-[3fr_2fr] gap-6 items-start">
        <MentorProfileTab onNotice={onNotice} />
        {data?.approvalStatus === 'APPROVED' && (
          <section aria-labelledby="as-seen" className={`${CARD} space-y-4`}>
            <h2 id="as-seen" className="text-mauve">Students see you like this</h2>
            <div className="flex items-center gap-4">
              <Avatar person={data} large />
              <div className="min-w-0 break-words">
                <p className="text-xl font-bold">{data.firstName} {data.lastName}</p>
                <p>{describeStanding(data)}</p>
              </div>
            </div>
            {data.photoUrl && <p className="text-mauve">Your photo shows in Find a tutor.</p>}
            {data.bio && <p className="text-mauve break-words">{data.bio}</p>}
          </section>
        )}
      </div>
      <p className="xl:hidden text-mauve">Signed in as {user?.email}</p>
      <div className="lg:hidden">
        <LogoutButton label="Log out of this device" className={LINK} />
      </div>
    </div>
  );
}

export default MentorProfilePage;
