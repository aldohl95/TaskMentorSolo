import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useEffect, useRef, useState, type FormEvent } from 'react';
import { tutorDirectoryQuery, tutoredSubjectsQuery } from '../api/queries.ts';
import type { MentorProfileResponse, SubjectId } from '../api/schemas.ts';
import { INPUT_CLASS } from '../utils/inputClass';
import { CHIP, MAIN_BUTTON, PAGE_TITLE, TALL_QUIET_BUTTON } from '../utils/styles';
import { momentsShown } from '../utils/tutorTimes';
import useNow from '../utils/useNow';
import useReloadWhenPassed from '../utils/useReloadWhenPassed';
import BookSessionDialog from './BookSessionDialog';
import Field from './Field';
import Loaded from './Loaded';
import LoadFailed from './LoadFailed';
import TutorCard from './TutorCard';

const PAGE = 20;
const MOST = 500;

interface FindTutorPageProps {
  subjectId: SubjectId | null;
  onSubject: (id: SubjectId | null) => void;
  onBooked: () => void;
}

function FindTutorPage({ subjectId, onSubject, onBooked }: FindTutorPageProps) {
  const [keyword, setKeyword] = useState('');
  const [searched, setSearched] = useState('');
  const [courseNumber, setCourseNumber] = useState('');
  const [selected, setSelected] = useState<MentorProfileResponse | null>(null);
  const [size, setSize] = useState(PAGE);
  const firstNew = useRef<HTMLHeadingElement>(null);
  const askedWith = useRef<HTMLButtonElement>(null);
  const queryClient = useQueryClient();
  const now = useNow();
  const subjects = useQuery(tutoredSubjectsQuery);
  const subject = subjects.data?.find((option) => option.subjectId === subjectId);
  const number = subject?.courseNumbers.find((option) => option === courseNumber);
  const filters = {
    ...(searched && { keyword: searched }),
    ...(subject && { subjectId: subject.subjectId }),
    ...(number && { courseNumber: number })
  };
  const { data, isError, refetch } = useQuery(tutorDirectoryQuery(filters, size));
  const before = data ? undefined : queryClient.getQueryData(tutorDirectoryQuery(filters, size - PAGE).queryKey);
  const shown = data ?? before;
  useReloadWhenPassed(momentsShown(shown?.tutors ?? []), now, refetch);

  useEffect(() => {
    if (!data || !askedWith.current) return;
    const buttonGone = !askedWith.current.isConnected;
    askedWith.current = null;
    if (buttonGone && document.activeElement === document.body) firstNew.current?.focus();
  }, [data]);

  const showMore = (button: HTMLButtonElement) => {
    if (before) return;
    askedWith.current = button;
    setSize(size + PAGE);
  };

  const tryMoreAgain = (button: HTMLButtonElement) => {
    askedWith.current = button;
    refetch();
  };

  const startOver = () => {
    askedWith.current = null;
    setSize(PAGE);
  };

  const handleSearch = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (keyword === searched) refetch();
    else {
      setSearched(keyword);
      startOver();
    }
  };

  const handleSubject = (chosen: SubjectId | null) => {
    onSubject(chosen);
    setCourseNumber('');
    startOver();
  };

  const handleCourse = (chosen: string) => {
    setCourseNumber(chosen);
    startOver();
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
                  <select value={number ?? ''} onChange={(e) => handleCourse(e.target.value)} className={INPUT_CLASS}>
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

      <Loaded query={{ data: shown?.tutors, isError: isError && !before, refetch }} what="mentors">
        {(cards) =>
          cards.length === 0 ? (
            <p className="text-lg">No tutors match. Try another subject or a shorter search.</p>
          ) : (
            <>
              <p className="text-mauve">All times are campus time.</p>
              <div className="grid lg:grid-cols-2 gap-5">
                {cards.map((card, index) => (
                  <TutorCard
                    key={card.mentor.mentorId}
                    card={card}
                    courseChosen={number !== undefined}
                    now={now}
                    nameRef={index === size - PAGE ? firstNew : undefined}
                    onSeeTimes={setSelected}
                  />
                ))}
              </div>
              {before && isError ? (
                <LoadFailed message="We couldn't load more tutors." onRetry={tryMoreAgain} />
              ) : before || (shown?.more && size < MOST) ? (
                <button type="button" onClick={(e) => showMore(e.currentTarget)} aria-disabled={before !== undefined} className={TALL_QUIET_BUTTON}>
                  {before ? 'Loading...' : 'Show more'}
                </button>
              ) : (
                shown?.more && <p>Showing the first {MOST} tutors. Choose a subject or search to narrow the list.</p>
              )}
            </>
          )
        }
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

export default FindTutorPage;
