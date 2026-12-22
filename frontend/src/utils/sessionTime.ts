import { campusDate, campusTimeRange } from './campusTime';

export const sessionTime = (session: { startsAt: string; endsAt: string }) =>
  `${campusDate(session.startsAt)}, ${campusTimeRange(session)}`;
