import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import useAuth from '../auth/useAuth';
import type { Notify } from '../utils/notice';
import { CARD, LINK, MAIN_BUTTON, PAGE_TITLE, SECTION_TITLE } from '../utils/styles';
import ApplyToMentor from './ApplyToMentor';
import LogoutButton from './LogoutButton';
import StudentProfileTab from './StudentProfileTab';

function StudentProfilePage({ onNotice }: { onNotice: Notify }) {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [applying, setApplying] = useState(false);
  const canApply = user !== null && !user.roles.includes('MENTOR');
  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>My Profile</h1>
      <div className="grid lg:grid-cols-2 gap-6 items-start">
        <StudentProfileTab onNotice={onNotice} />
        {canApply &&
          (applying ? (
            <ApplyToMentor onNotice={onNotice} onApplied={() => navigate('/mentor/profile')} />
          ) : (
            <section className={`${CARD} bg-peach-soft! space-y-4`}>
              <h2 className={SECTION_TITLE}>Good at a course?</h2>
              <p>
                You can tutor other students and keep booking sessions yourself. Staff approve each tutor and course.
              </p>
              <button type="button" onClick={() => setApplying(true)} className={MAIN_BUTTON}>
                Become a tutor
              </button>
            </section>
          ))}
      </div>
      <p className="xl:hidden text-mauve">Signed in as {user?.email}</p>
      <div className="lg:hidden">
        <LogoutButton label="Log out of this device" className={LINK} />
      </div>
    </div>
  );
}

export default StudentProfilePage;
