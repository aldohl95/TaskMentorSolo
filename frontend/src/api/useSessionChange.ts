import type { FormEvent } from 'react';
import { KEYS } from './queries.ts';
import useSave from './useSave.ts';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';

interface SessionChangeOptions<Result> {
  onNotice: Notify;
  onClose: () => void;
  failure: string;
  outcome: (result: Result) => string;
}

export default function useSessionChange<Result>(
  save: () => Promise<Result>,
  preview: { refetch: () => unknown },
  { onNotice, onClose, failure, outcome }: SessionChangeOptions<Result>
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
      return outcome(result);
    });
  };

  return { submit, pending: change.isPending };
}
