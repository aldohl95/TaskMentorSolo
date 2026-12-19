import { useState, type FormEvent } from 'react';
import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { AdminMentorResponse, Standing } from '../api/schemas.ts';
import adminMentorService from '../services/adminMentorService';
import type { Notify } from '../utils/notice';
import { STANDING_LABEL } from '../utils/standing';
import withNotice from '../utils/withNotice';
import StandingSelect from './StandingSelect';

function ChangeStanding({ mentor, onNotice }: { mentor: AdminMentorResponse; onNotice: Notify }) {
  const [chosen, setChosen] = useState<Standing>(mentor.standing);
  const change = useSave(
    (standing: Standing) => adminMentorService.changeStanding(mentor.mentorId, standing),
    [KEYS.adminMentors, KEYS.adminCourses]
  );

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to change the standing', async () => {
      await change.mutateAsync(chosen);
      return `${mentor.firstName} ${mentor.lastName} is now shown as ${STANDING_LABEL[chosen]}.`;
    });
  };

  return (
    <form onSubmit={handleSubmit} className="flex items-end gap-2 pt-2">
      <StandingSelect label="Standing" value={chosen} onChange={setChosen} />
      <button
        type="submit"
        disabled={change.isPending || chosen === mentor.standing}
        className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
      >
        Change standing
      </button>
    </form>
  );
}

export default ChangeStanding;
