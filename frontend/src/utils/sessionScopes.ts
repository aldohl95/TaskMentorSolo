import type { SessionScope } from '../api/schemas.ts';

export const SCOPE_LABELS: Record<SessionScope, string> = {
  SESSION: 'This session only',
  DAY: 'This day only',
  LATER: 'This day and every later day'
};
