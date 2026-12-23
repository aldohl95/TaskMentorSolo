import useAuth from '../auth/useAuth';
import type { Notify } from '../utils/notice';
import { LINK, PAGE_TITLE } from '../utils/styles';
import LogoutButton from './LogoutButton';
import MentorProfileTab from './MentorProfileTab';

function MentorProfilePage({ onNotice }: { onNotice: Notify }) {
  const { user } = useAuth();
  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>My Profile</h1>
      <MentorProfileTab onNotice={onNotice} />
      <p className="xl:hidden text-mauve">Signed in as {user?.email}</p>
      <div className="lg:hidden">
        <LogoutButton label="Log out of this device" className={LINK} />
      </div>
    </div>
  );
}

export default MentorProfilePage;
