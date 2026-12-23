import { useQuery } from '@tanstack/react-query';
import { dropInsQuery } from '../api/queries.ts';
import type { MentorId } from '../api/schemas.ts';
import { isOver, placeOf } from '../utils/bookings';
import { courseNames } from '../utils/courseName';
import { LINK } from '../utils/styles';
import { dropInWhen, hasStarted } from '../utils/tutorTimes';
import useNow from '../utils/useNow';
import useReloadWhenPassed from '../utils/useReloadWhenPassed';
import Loaded from './Loaded';

function DropInHours({ mentorId }: { mentorId: MentorId }) {
  const now = useNow();
  const query = useQuery(dropInsQuery(mentorId));
  useReloadWhenPassed(query.data?.dropIns.map(({ endsAt }) => endsAt) ?? [], now, query.refetch);
  const dropIns = query.data?.dropIns.filter((dropIn) => !isOver(dropIn, now));
  if (!query.isError && !dropIns?.length) return null;

  return (
    <section className="space-y-2">
      <h3 className="font-semibold">Drop-in hours, no booking needed</h3>
      <Loaded query={{ data: dropIns, isError: query.isError, refetch: query.refetch }} what="drop-in hours">
        {(shown) => (
          <>
            <ul className="space-y-2">
              {shown.map((dropIn) => (
                <li key={dropIn.slotId} className="flex flex-wrap items-center gap-x-3 px-4 py-2.5 rounded-2xl bg-lilac">
                  <span className="font-semibold">
                    {hasStarted(dropIn, now) && 'On now, '}{dropInWhen(dropIn, now)}
                  </span>
                  {dropIn.meetingLink ? (
                    <a href={dropIn.meetingLink} target="_blank" rel="noopener noreferrer" className={LINK}>Join online</a>
                  ) : (
                    <span>{placeOf(dropIn)}</span>
                  )}
                  <span className="text-mauve">{courseNames(dropIn.courses)}</span>
                </li>
              ))}
            </ul>
            {query.data?.more && <p className="text-mauve">Showing the next {shown.length}.</p>}
            <p className="text-mauve">
              To check in, you need your college ID on your profile and the code your tutor shows.
            </p>
          </>
        )}
      </Loaded>
    </section>
  );
}

export default DropInHours;
