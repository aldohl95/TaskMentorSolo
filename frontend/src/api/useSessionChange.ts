import type { UseQueryResult } from '@tanstack/react-query';
import type { FormEvent } from 'react';
import { KEYS } from './queries.ts';
import type { SessionChangePreview, SessionChangeResponse } from './schemas.ts';
import useSave from './useSave.ts';
import { sessionChangeOutcome } from '../utils/bookingOutcome';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';

export default function useSessionChange(
  save: () => Promise<SessionChangeResponse>,
  preview: UseQueryResult<SessionChangePreview>,
  { onNotice, onClose, failure }: { onNotice: Notify; onClose: () => void; failure: string }
) {
  const change = useSave(save, [KEYS.slots, KEYS.bookings, KEYS.mentorProfile, KEYS.courses]);

  const submit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, failure, async () => {
      const result = await change.mutateAsync(undefined).catch((error: unknown) => {
        void preview.refetch();
        throw error;
      });
      onClose();
      return sessionChangeOutcome(result).join(' ');
    });
  };

  return { submit, pending: change.isPending };
}
