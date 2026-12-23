import type { DropInResponse, TutorCardResponse } from '../api/schemas.ts';
import { isOver, placeOf } from './bookings';
import { campusClockTime, dayAndTime } from './campusTime';

export const hasStarted = ({ startsAt }: { startsAt: string }, now: number) => Date.parse(startsAt) <= now;

export const openStill = ({ nextOpen, nextDropIn }: TutorCardResponse, now: number) => ({
  nextOpen: nextOpen && !hasStarted(nextOpen, now) ? nextOpen : null,
  nextDropIn: nextDropIn && !isOver(nextDropIn, now) ? nextDropIn : null
});

export const momentsShown = (cards: TutorCardResponse[]) =>
  cards.flatMap(({ nextOpen, nextDropIn }) => [
    ...(nextOpen ? [nextOpen.startsAt] : []),
    ...(nextDropIn ? [nextDropIn.endsAt] : [])
  ]);

export const dropInWhen = (dropIn: DropInResponse, now: number) => {
  const until = campusClockTime(dropIn.endsAt);
  return hasStarted(dropIn, now) ? `until ${until}` : `${dayAndTime(dropIn.startsAt, now)} to ${until}`;
};

export const placeInLine = (dropIn: DropInResponse) => (dropIn.mode === 'ONLINE' ? 'online' : placeOf(dropIn));
