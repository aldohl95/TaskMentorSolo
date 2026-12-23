import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { KEYS, mentorProfileQuery, myCoursesQuery, openSubjectsQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { CourseRequest, OwnCourseResponse, SubjectResponse } from '../api/schemas.ts';
import courseService from '../services/courseService';
import { courseName } from '../utils/courseName';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import DropCourse from './DropCourse';
import Field from './Field';
import Loaded from './Loaded';
import NeedsApproval from './NeedsApproval';
import { BAD_NOTICE, CARD, MAIN_BUTTON, QUIET_BUTTON, SECTION_TITLE } from '../utils/styles';

const STATUS: Record<OwnCourseResponse['status'], string> = {
  WAITING: 'Waiting for approval',
  APPROVED: 'Approved. Students can book you for it.',
  REFUSED: 'Not approved',
  WITHDRAWN: 'Approval taken back',
  DROPPED: 'Dropped'
};

const AFFECTED = [KEYS.courses, KEYS.subjects, KEYS.mentorProfile];

const asked = (course: { subject: string; number: string }) => `You asked for ${courseName(course)}.`;

function AskForCourse({ subjects, onNotice }: { subjects: SubjectResponse[]; onNotice: Notify }) {
  const [subjectId, setSubjectId] = useState('');
  const [number, setNumber] = useState('');
  const ask = useSave(courseService.ask, AFFECTED);
  const chosen = subjects.find((subject) => String(subject.subjectId) === subjectId);

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (!chosen) return;
    return withNotice(onNotice, 'Failed to ask for this course', async () => {
      const course = await ask.mutateAsync({ subjectId: chosen.subjectId, number });
      setNumber('');
      return asked(course);
    });
  };

  if (subjects.length === 0) return <p className="text-mauve">An admin hasn’t added any subjects yet.</p>;

  return (
    <form onSubmit={handleSubmit} className="space-y-4">
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
        <Field label="Subject *">
          <select required value={chosen ? subjectId : ''} onChange={(e) => setSubjectId(e.target.value)} className={INPUT_CLASS}>
            <option value="" disabled>Choose one</option>
            {subjects.map((subject) => (
              <option key={subject.subjectId} value={subject.subjectId}>{subject.name}</option>
            ))}
          </select>
        </Field>
        <Field label="Course number *">
          <input
            required
            maxLength={20}
            value={number}
            onChange={(e) => setNumber(e.target.value)}
            placeholder="e.g., 151"
            className={INPUT_CLASS}
          />
        </Field>
      </div>
      <button type="submit" disabled={ask.isPending} className={MAIN_BUTTON}>
        Ask for approval
      </button>
    </form>
  );
}

function CourseCard({ course, onNotice }: { course: OwnCourseResponse; onNotice: Notify }) {
  const ask = useSave((request: CourseRequest) => courseService.ask(request), AFFECTED);
  const cancel = useSave(() => courseService.cancelRequest(course.courseId), AFFECTED);

  const handleAskAgain = () =>
    withNotice(onNotice, 'Failed to ask for this course', async () =>
      asked(await ask.mutateAsync({ subjectId: course.subjectId, number: course.number }))
    );

  const handleCancel = () =>
    withNotice(onNotice, 'Failed to cancel this request', async () => {
      await cancel.mutateAsync(undefined);
      return `You cancelled your request for ${courseName(course)}.`;
    });

  return (
    <li className="py-5 border-t border-line first:border-t-0 space-y-2 break-words">
      <h3 className="text-lg font-bold break-words">{courseName(course)}</h3>
      <p>{STATUS[course.status]}</p>
      {course.reason && <p className={`whitespace-pre-wrap ${BAD_NOTICE}`}>{course.reason}</p>}
      {course.status === 'WAITING' && (
        <button type="button" disabled={cancel.isPending} onClick={handleCancel} className={QUIET_BUTTON}>
          Cancel request
        </button>
      )}
      {course.status === 'APPROVED' && <DropCourse course={course} onNotice={onNotice} />}
      {(course.status === 'REFUSED' || course.status === 'WITHDRAWN') && (
        <button type="button" disabled={ask.isPending} onClick={handleAskAgain} className={MAIN_BUTTON}>
          Ask again
        </button>
      )}
    </li>
  );
}

function OpenCourses({ onNotice }: { onNotice: Notify }) {
  const subjects = useQuery(openSubjectsQuery);
  const courses = useQuery(myCoursesQuery);
  return (
    <div className="space-y-8 min-w-0">
      <section className="space-y-3.5">
        <h2 className={SECTION_TITLE}>Your courses</h2>
        <Loaded query={courses} what="your courses">
          {(loaded) =>
            loaded.length === 0 ? (
              <p>You haven’t asked for any courses yet.</p>
            ) : (
              <ul className={`${CARD} py-1!`}>
                {loaded.map((course) => (
                  <CourseCard key={course.courseId} course={course} onNotice={onNotice} />
                ))}
              </ul>
            )
          }
        </Loaded>
      </section>
      <section className={`${CARD} space-y-4`}>
        <div>
          <h2 className={SECTION_TITLE}>Ask for a course</h2>
          <p className="text-mauve">An admin approves each course before students can book you for it.</p>
        </div>
        <Loaded query={subjects} what="subjects">
          {(loaded) => <AskForCourse subjects={loaded} onNotice={onNotice} />}
        </Loaded>
      </section>
    </div>
  );
}

function CoursesTab({ onNotice }: { onNotice: Notify }) {
  const profile = useQuery(mentorProfileQuery);
  return (
    <Loaded query={profile} what="your profile">
      {(data) => {
        if (data === null) {
          return (
            <div className={CARD}>
              Save your profile first, then ask for the courses you want to tutor.
            </div>
          );
        }
        if (data.approvalStatus === 'REMOVED') return <NeedsApproval to="ask for courses" status="REMOVED" />;
        return <OpenCourses onNotice={onNotice} />;
      }}
    </Loaded>
  );
}

export default CoursesTab;
