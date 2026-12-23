import { useQuery } from '@tanstack/react-query';
import { courseRequestsQuery } from '../api/queries.ts';
import type { AdminCourseResponse } from '../api/schemas.ts';
import courseService from '../services/courseService';
import { courseName } from '../utils/courseName';
import type { Notify } from '../utils/notice';
import { describeStanding } from '../utils/standing';
import Loaded from './Loaded';
import Review from './Review';
import { CARD, LINK, SECTION_TITLE } from '../utils/styles';

function CourseRequest({ request, onNotice }: { request: AdminCourseResponse; onNotice: Notify }) {
  const { courseId, mentor, email, approvedTutors } = request;
  const name = courseName(request);
  const mentorName = `${mentor.firstName} ${mentor.lastName}`;
  return (
    <li className={`${CARD} space-y-2 break-words`}>
      <h3 className="text-xl font-bold">{name}</h3>
      <p className="font-semibold">{mentorName}</p>
      <p>{describeStanding(mentor)}</p>
      <p>
        <a href={`mailto:${email}`} className={LINK}>{email}</a>
      </p>
      <p>
        {approvedTutors === 1
          ? '1 mentor is approved for this course'
          : `${approvedTutors} mentors are approved for this course`}
      </p>
      <Review
        what="course"
        approvedText={`${mentorName} is approved for ${name}.`}
        refusedText={`${name} was refused, and ${mentorName} will see your reason.`}
        approve={() => courseService.approve(courseId)}
        refuse={(reason) => courseService.refuse(courseId, reason)}
        onNotice={onNotice}
      />
    </li>
  );
}

function CourseRequestsTab({ onNotice }: { onNotice: Notify }) {
  const requests = useQuery(courseRequestsQuery);
  return (
    <section className="space-y-3.5 min-w-0">
      <h2 className={SECTION_TITLE}>Waiting for approval</h2>
      <Loaded query={requests} what="course requests">
        {(loaded) =>
          loaded.length === 0 ? (
            <p className="text-mauve">No courses are waiting for approval.</p>
          ) : (
            <ul className="space-y-4">
              {loaded.map((request) => (
                <CourseRequest key={request.courseId} request={request} onNotice={onNotice} />
              ))}
            </ul>
          )
        }
      </Loaded>
    </section>
  );
}

export default CourseRequestsTab;
