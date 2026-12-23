import type { Ref } from 'react';
import type { MentorProfileResponse, TutorCardResponse } from '../api/schemas.ts';
import { dayAndTime } from '../utils/campusTime';
import { courseName, courseNames } from '../utils/courseName';
import { describeStanding } from '../utils/standing';
import { CARD, MAIN_BUTTON } from '../utils/styles';
import { dropInWhen, hasStarted, openStill, placeInLine } from '../utils/tutorTimes';
import Avatar from './Avatar';

const LONGEST_BIO = 140;

const tutors = (mentor: MentorProfileResponse) =>
  (mentor.tasks ?? [])
    .flatMap(({ course }) => (course ? [courseName(course)] : []))
    .sort((a, b) => a.localeCompare(b, 'en', { numeric: true }))
    .join(', ');

const shortBio = (bio: string) => (bio.length > LONGEST_BIO ? `${bio.slice(0, LONGEST_BIO).trimEnd()}…` : bio);

interface TutorCardProps {
  card: TutorCardResponse;
  courseChosen: boolean;
  now: number;
  nameRef?: Ref<HTMLHeadingElement> | undefined;
  onSeeTimes: (mentor: MentorProfileResponse) => void;
}

function TutorCard({ card, courseChosen, now, nameRef, onSeeTimes }: TutorCardProps) {
  const { mentor } = card;
  const { nextOpen, nextDropIn } = openStill(card, now);
  return (
    <article className={`${CARD} flex flex-col gap-3.5 min-w-0`}>
      <div className="flex items-center gap-4">
        <Avatar person={mentor} photoUrl={mentor.photoUrl} large />
        <div className="min-w-0">
          <h2 ref={nameRef} tabIndex={-1} className="text-xl font-bold leading-snug break-words">
            {mentor.firstName} {mentor.lastName}
          </h2>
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
      <div className="mt-auto pt-1 space-y-3.5">
        {nextOpen && (
          <p className="font-semibold break-words">
            Next open: {dayAndTime(nextOpen.startsAt, now)}
            {nextOpen.coursesOnly && !courseChosen && ` (${courseNames(nextOpen.courses)} only)`}
          </p>
        )}
        {nextDropIn && (
          <p className="font-semibold break-words">
            {hasStarted(nextDropIn, now) ? 'Drop-in on now, ' : 'Next drop-in: '}
            {dropInWhen(nextDropIn, now)}, {placeInLine(nextDropIn)} ({courseNames(nextDropIn.courses)})
          </p>
        )}
        {!card.nextOpen && !card.nextDropIn && <p className="text-mauve">No times you can book right now</p>}
        <button
          type="button"
          onClick={() => onSeeTimes(mentor)}
          aria-label={`See times with ${mentor.firstName} ${mentor.lastName}`}
          className={MAIN_BUTTON}
        >
          See times
        </button>
      </div>
    </article>
  );
}

export default TutorCard;
