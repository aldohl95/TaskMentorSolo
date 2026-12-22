import type { CourseId, CourseTag } from '../api/schemas.ts';
import { courseName } from '../utils/courseName';

interface TopicChoiceProps {
  name: string;
  courses: CourseTag[];
  chosen: CourseId[] | null;
  onChoose: (chosen: CourseId[] | null) => void;
  coursesRequired?: boolean;
}

function TopicChoice({ name, courses, chosen, onChoose, coursesRequired = false }: TopicChoiceProps) {
  const toggle = (courseId: CourseId, listed: boolean) =>
    onChoose(listed ? [...(chosen ?? []), courseId] : (chosen ?? []).filter((id) => id !== courseId));

  return (
    <fieldset className="space-y-1 text-sm text-gray-700">
      <legend className="font-medium mb-1">What can students book?</legend>
      {!coursesRequired && (
        <label className="flex items-center gap-2">
          <input type="radio" name={name} checked={chosen === null} onChange={() => onChoose(null)} />
          <span>Any topic</span>
        </label>
      )}
      <label className="flex items-center gap-2">
        <input
          type="radio"
          name={name}
          disabled={courses.length === 0}
          checked={chosen !== null}
          onChange={() => onChoose([])}
        />
        <span>Only these courses</span>
      </label>
      {chosen !== null && (
        <div className="pl-6 space-y-1">
          {courses.map((course) => (
            <label key={course.courseId} className="flex items-center gap-2">
              <input
                type="checkbox"
                checked={chosen.includes(course.courseId)}
                onChange={(e) => toggle(course.courseId, e.target.checked)}
              />
              <span>{courseName(course)}</span>
            </label>
          ))}
          {chosen.length === 0 && (
            <p className="text-gray-600">
              {courses.length > 0
                ? 'Choose at least one.'
                : 'You have no approved courses to list. Choose any topic, or wait for a course to be approved.'}
            </p>
          )}
        </div>
      )}
    </fieldset>
  );
}

export default TopicChoice;
