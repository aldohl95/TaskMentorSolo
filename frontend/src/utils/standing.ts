import type { MentorProfileResponse, Standing } from '../api/schemas.ts';

export const STANDING_LABEL: Record<Standing, string> = {
  STUDENT: 'Peer',
  PROFESSOR: 'Professor',
  PROFESSIONAL: 'Professional'
};

type StandingFields = Pick<
  MentorProfileResponse,
  'standing' | 'major' | 'gradYear' | 'department' | 'roleTitle' | 'company'
>;

const DETAILS: Record<Standing, (mentor: StandingFields) => (string | null)[]> = {
  STUDENT: ({ major, gradYear }) => [major, gradYear === null ? null : `class of ${gradYear}`],
  PROFESSOR: ({ department }) => [department],
  PROFESSIONAL: ({ roleTitle, company }) => [roleTitle, company]
};

export const describeStanding = (mentor: StandingFields): string => {
  const label = STANDING_LABEL[mentor.standing];
  const details = DETAILS[mentor.standing](mentor).filter(Boolean).join(', ');
  return details ? `${label}: ${details}` : label;
};
