import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { mentorSearchQuery, tutoredSubjectsQuery } from '../api/queries.ts';
import type { MentorProfileResponse } from '../api/schemas.ts';
import { describeStanding } from '../utils/standing';
import useAuth from '../auth/useAuth';
import { courseName } from '../utils/courseName';
import { INPUT_CLASS } from '../utils/inputClass';
import BookSessionDialog from './BookSessionDialog';
import Field from './Field';
import Loaded from './Loaded';

const tutors = (mentor: MentorProfileResponse) =>
  (mentor.tasks ?? [])
    .flatMap(({ course }) => (course ? [courseName(course)] : []))
    .sort((a, b) => a.localeCompare(b, 'en', { numeric: true }))
    .join(', ');

function FindMentorsTab({ onBooked }: { onBooked: () => void }) {
  const [keyword, setKeyword] = useState('');
  const [searched, setSearched] = useState('');
  const [subjectId, setSubjectId] = useState('');
  const [courseNumber, setCourseNumber] = useState('');
  const [selected, setSelected] = useState<MentorProfileResponse | null>(null);
  const { user } = useAuth();
  const subjects = useQuery(tutoredSubjectsQuery);
  const subject = subjects.data?.find((option) => String(option.subjectId) === subjectId);
  const number = subject?.courseNumbers.find((option) => option === courseNumber);
  const mentors = useQuery(
    mentorSearchQuery({
      ...(searched && { keyword: searched }),
      ...(subject && { subjectId: subject.subjectId }),
      ...(number && { courseNumber: number })
    })
  );

  const handleSearch = () => {
    if (keyword === searched) mentors.refetch();
    else setSearched(keyword);
  };

  const handleSubject = (chosen: string) => {
    setSubjectId(chosen);
    setCourseNumber('');
  };

  const handleBooked = () => {
    setSelected(null);
    onBooked();
  };

  return (
    <div>
      <div className="bg-white shadow rounded-lg p-6 mb-6">
        <div className="flex gap-2">
          <input
            type="text"
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            placeholder="Search by name, company, department, major, expertise..."
            className="flex-1 px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
          />
          <button
            onClick={handleSearch}
            className="px-6 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-indigo-500"
          >
            Search
          </button>
        </div>
        <div className="mt-4">
          <Loaded query={subjects} what="subjects">
            {(options) => (
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <Field label="Subject">
                  <select
                    value={subject ? subjectId : ''}
                    onChange={(e) => handleSubject(e.target.value)}
                    className={INPUT_CLASS}
                  >
                    <option value="">Any subject</option>
                    {options.map((option) => (
                      <option key={option.subjectId} value={option.subjectId}>{option.name}</option>
                    ))}
                  </select>
                </Field>
                {subject && (
                  <Field label="Course">
                    <select
                      value={number ?? ''}
                      onChange={(e) => setCourseNumber(e.target.value)}
                      className={INPUT_CLASS}
                    >
                      <option value="">Any course</option>
                      {subject.courseNumbers.map((option) => (
                        <option key={option} value={option}>{subject.name} {option}</option>
                      ))}
                    </select>
                  </Field>
                )}
              </div>
            )}
          </Loaded>
        </div>
      </div>

      <Loaded query={mentors} what="mentors">
        {(results) => {
          const found = results.filter((mentor) => mentor.userId !== user?.userId);
          return found.length === 0 ? (
            <p className="text-gray-600">No mentors found.</p>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
              {found.map((mentor) => (
                <div key={mentor.mentorId} className="bg-white shadow rounded-lg p-6">
                  <div className="flex items-center mb-4">
                    {mentor.photoUrl ? (
                      <img src={mentor.photoUrl} alt={mentor.firstName} className="w-16 h-16 rounded-full mr-4" />
                    ) : (
                      <div className="w-16 h-16 rounded-full bg-indigo-100 flex items-center justify-center mr-4">
                        <span className="text-xl font-bold text-indigo-600">
                          {mentor.firstName?.[0]}{mentor.lastName?.[0]}
                        </span>
                      </div>
                    )}
                    <div>
                      <h3 className="font-bold text-lg">{mentor.firstName} {mentor.lastName}</h3>
                      <p className="text-sm text-gray-600">{describeStanding(mentor)}</p>
                    </div>
                  </div>
                  <p className="text-sm text-gray-600 mb-4">{mentor.bio?.substring(0, 100)}...</p>
                  {tutors(mentor) && <p className="text-sm text-gray-700 mb-4">Tutors: {tutors(mentor)}</p>}
                  {mentor.expertise && (
                    <p className="text-xs text-gray-500 mb-4">
                      <span className="font-semibold">Expertise:</span> {mentor.expertise}
                    </p>
                  )}
                  <button
                    onClick={() => setSelected(mentor)}
                    className="w-full py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-indigo-500"
                  >
                    Book Session
                  </button>
                </div>
              ))}
            </div>
          );
        }}
      </Loaded>

      {selected && (
        <BookSessionDialog
          key={selected.mentorId}
          mentor={selected}
          course={subject && number ? { subjectId: subject.subjectId, number } : null}
          onClose={() => setSelected(null)}
          onBooked={handleBooked}
        />
      )}
    </div>
  );
}

export default FindMentorsTab;
