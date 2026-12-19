import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { AdminMentorResponse } from '../api/schemas.ts';
import adminMentorService from '../services/adminMentorService';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';

function RestoreMentor({ mentor, onNotice }: { mentor: AdminMentorResponse; onNotice: Notify }) {
  const restore = useSave(() => adminMentorService.restore(mentor.mentorId), [KEYS.adminMentors, KEYS.adminCourses]);

  const handleRestore = () =>
    withNotice(onNotice, 'Failed to restore this mentor', async () => {
      await restore.mutateAsync(undefined);
      return `${mentor.firstName} ${mentor.lastName} is a mentor again. Their cancelled sessions stay cancelled.`;
    });

  return (
    <button
      type="button"
      disabled={restore.isPending}
      onClick={handleRestore}
      className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
    >
      Restore
    </button>
  );
}

export default RestoreMentor;
