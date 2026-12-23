import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { mentorSearchQuery, tutoredSubjectsQuery } from '../api/queries.ts';
import type { MentorProfileResponse, SubjectId } from '../api/schemas.ts';
import useAuth from '../auth/useAuth';
import { courseName } from '../utils/courseName';
import { INPUT_CLASS } from '../utils/inputClass';
import { describeStanding } from '../utils/standing';
import { CARD, CHIP, MAIN_BUTTON, PAGE_TITLE } from '../utils/styles';
import Avatar from './Avatar';
import BookSessionDialog from './BookSessionDialog';
import Field from './Field';
import Loaded from './Loaded';

const LONGEST_BIO = 140;

const tutors = (mentor: MentorProfileResponse) =>
  (mentor.tasks ?? [])
    .flatMap(({ course }) => (course ? [courseName(course)] : []))
    .sort((a, b) => a.localeCompare(b, 'en', { numeric: true }))
    .join(', ');

const shortBio = (bio: string) => (bio.length > LONGEST_BIO ? `${bio.slice(0, LONGEST_BIO).trimEnd()}…` : bio);

interface FindMentorsTabProps {
  subjectId: SubjectId | null;
  onSubject: (id: SubjectId | null) => void;
  onBooked: () => void;
}

function FindMentorsTab({ subjectId, onSubject, onBooked }: FindMentorsTabProps) {
  const [keyword, setKeyword] = useState('');
  const [searched, setSearched] = useState('');
  const [courseNumber, setCourseNumber] = useState('');
  const [selected, setSelected] = useState<MentorProfileResponse | null>(null);
  const { user } = useAuth();
  const subjects = useQuery(tutoredSubjectsQuery);
  const subject = subjects.data?.find((option) => option.subjectId === subjectId);
  const number = subject?.courseNumbers.find((option) => option === courseNumber);
  const mentors = useQuery(
    mentorSearchQuery({
      ...(searched && { keyword: searched }),
      ...(subject && { subjectId: subject.subjectId }),
      ...(number && { courseNumber: number })
    })
  );

  const handleSearch = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (keyword === searched) mentors.refetch();
    else setSearched(keyword);
  };

  const handleSubject = (chosen: SubjectId | null) => {
    onSubject(chosen);
    setCourseNumber('');
  };

  const handleBooked = () => {
    setSelected(null);
    onBooked();
  };

  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>Who can help you?</h1>
      <form role="search" onSubmit={handleSearch} className="flex flex-wrap items-end gap-3">
        <div className="flex-1 basis-40">
          <Field label="Search by name, company, major or expertise">
            <input
              type="search"
              value={keyword}
              onChange={(e) => setKeyword(e.target.value)}
              placeholder="Try calculus"
              className={`${INPUT_CLASS} min-h-14 rounded-full px-6 text-lg`}
            />
          </Field>
        </div>
        <button type="submit" className={`${MAIN_BUTTON} min-h-14`}>Search</button>
      </form>
      <Loaded query={subjects} what="subjects">
        {(options) => (
          <div className="flex flex-wrap items-end gap-x-6 gap-y-4">
            <div role="group" aria-label="Subject" className="flex flex-wrap gap-2.5">
              <button type="button" aria-pressed={!subject} onClick={() => handleSubject(null)} className={CHIP}>
                All
              </button>
              {options.map((option) => (
                <button
                  key={option.subjectId}
                  type="button"
                  aria-pressed={option.subjectId === subject?.subjectId}
                  onClick={() => handleSubject(option.subjectId)}
                  className={CHIP}
                >
                  {option.name}
                </button>
              ))}
            </div>
            {subject && (
              <div className="w-full sm:w-60">
                <Field label="Course">
                  <select value={number ?? ''} onChange={(e) => setCourseNumber(e.target.value)} className={INPUT_CLASS}>
                    <option value="">Any course</option>
                    {subject.courseNumbers.map((option) => (
                      <option key={option} value={option}>{subject.name} {option}</option>
                    ))}
                  </select>
                </Field>
              </div>
            )}
          </div>
        )}
      </Loaded>

      <Loaded query={mentors} what="mentors">
        {(results) => {
          const found = results.filter((mentor) => mentor.userId !== user?.userId);
          return found.length === 0 ? (
            <p className="text-lg">No tutors match. Try another subject or a shorter search.</p>
          ) : (
            <div className="grid lg:grid-cols-2 gap-5">
              {found.map((mentor) => (
                <article key={mentor.mentorId} className={`${CARD} flex flex-col gap-3.5 min-w-0`}>
                  <div className="flex items-center gap-4">
                    <Avatar person={mentor} photoUrl={mentor.photoUrl} large />
                    <div className="min-w-0">
                      <h2 className="text-xl font-bold leading-snug break-words">{mentor.firstName} {mentor.lastName}</h2>
                      <p className="text-mauve break-words">{describeStanding(mentor)}</p>
                    </div>
                  </div>
                  {tutors(mentor) && <p className="font-semibold">Tutors: {tutors(mentor)}</p>}
                  {mentor.bio && <p className="text-mauve break-words">{shortBio(mentor.bio)}</p>}
                  {mentor.expertise && (
                    <p className="text-mauve break-words">
                      <span className="font-semibold">Expertise:</span> {mentor.expertise}
                    </p>
                  )}
                  <div className="mt-auto pt-1">
                    <button
                      type="button"
                      onClick={() => setSelected(mentor)}
                      aria-label={`See times with ${mentor.firstName} ${mentor.lastName}`}
                      className={MAIN_BUTTON}
                    >
                      See times
                    </button>
                  </div>
                </article>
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
