import { useQuery } from '@tanstack/react-query';
import { courseRequestsQuery } from '../api/queries.ts';
import type { AdminCourseResponse } from '../api/schemas.ts';
import courseService from '../services/courseService';
import { courseName } from '../utils/courseName';
import type { Notify } from '../utils/notice';
import { describeStanding } from '../utils/standing';
import Loaded from './Loaded';
import Review from './Review';

function CourseRequest({ request, onNotice }: { request: AdminCourseResponse; onNotice: Notify }) {
  const { courseId, mentor, email, approvedTutors } = request;
  const name = courseName(request);
  const mentorName = `${mentor.firstName} ${mentor.lastName}`;
  return (
    <li className="bg-white shadow rounded-lg p-6 space-y-2 text-sm text-gray-700 break-words">
      <h2 className="font-bold text-lg text-gray-900">{name}</h2>
      <p className="font-semibold">{mentorName}</p>
      <p>{describeStanding(mentor)}</p>
      <p>
        <a href={`mailto:${email}`} className="text-indigo-600 underline">{email}</a>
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
    <Loaded query={requests} what="course requests">
      {(loaded) =>
        loaded.length === 0 ? (
          <p className="text-gray-600">No courses are waiting for approval.</p>
        ) : (
          <ul className="space-y-4">
            {loaded.map((request) => (
              <CourseRequest key={request.courseId} request={request} onNotice={onNotice} />
            ))}
          </ul>
        )
      }
    </Loaded>
  );
}

export default CourseRequestsTab;
