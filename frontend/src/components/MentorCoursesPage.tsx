import type { Notify } from '../utils/notice';
import { PAGE_TITLE } from '../utils/styles';
import MentorCourses from './MentorCourses';
import MentorTopics from './MentorTopics';

function MentorCoursesPage({ onNotice }: { onNotice: Notify }) {
  return (
    <div className="space-y-7">
      <h1 className={PAGE_TITLE}>Courses and topics</h1>
      <div className="grid lg:grid-cols-2 gap-x-8 gap-y-10 items-start">
        <MentorCourses onNotice={onNotice} />
        <MentorTopics onNotice={onNotice} />
      </div>
    </div>
  );
}

export default MentorCoursesPage;
