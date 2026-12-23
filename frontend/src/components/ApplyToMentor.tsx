import { useQuery } from '@tanstack/react-query';
import { useEffect } from 'react';
import { mentorProfileQuery } from '../api/queries.ts';
import useAuth from '../auth/useAuth';
import type { Notify } from '../utils/notice';
import Loaded from './Loaded';
import { MentorProfileForm } from './MentorProfileSection';

function AlreadyApplied({ onFound }: { onFound: () => void }) {
  useEffect(onFound, [onFound]);
  return null;
}

function ApplyToMentor({ onNotice, onApplied }: { onNotice: Notify; onApplied: () => void }) {
  const { addRole } = useAuth();
  const profile = useQuery(mentorProfileQuery);
  const becomeMentor = () => {
    addRole('MENTOR');
    onApplied();
  };
  return (
    <Loaded query={profile} what="your application">
      {(found) =>
        found ? (
          <AlreadyApplied onFound={becomeMentor} />
        ) : (
          <MentorProfileForm profile={null} mode="apply" onNotice={onNotice} onApplied={becomeMentor} />
        )
      }
    </Loaded>
  );
}

export default ApplyToMentor;
