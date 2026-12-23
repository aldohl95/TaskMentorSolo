import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { endHoursPreviewQuery } from '../api/queries.ts';
import type { SlotResponse } from '../api/schemas.ts';
import useSessionChange from '../api/useSessionChange.ts';
import availabilityService from '../services/availabilityService';
import { sessionChangeOutcome } from '../utils/bookingOutcome';
import type { Notify } from '../utils/notice';
import CancelPreview from './CancelPreview';
import FormActions from './FormActions';

interface EndHoursProps {
  slot: SlotResponse;
  onNotice: Notify;
  onClose: () => void;
}

function EndHours({ slot, onNotice, onClose }: EndHoursProps) {
  const [reason, setReason] = useState('');
  const preview = useQuery(endHoursPreviewQuery(slot.slotId));
  const ready = preview.isSuccess && !preview.isFetching && reason.trim() !== '';

  const { submit, pending } = useSessionChange(
    () =>
      availabilityService.endHours(slot.slotId, {
        seenBookingIds: preview.data?.bookingIds ?? [],
        cancelReason: reason.trim()
      }),
    preview,
    { onNotice, onClose, failure: 'Failed to end these hours', outcome: sessionChangeOutcome }
  );

  return (
    <form onSubmit={submit} className="w-full space-y-3 py-3">
      <p>This session and every later one from the same weekly hours will be cancelled.</p>
      <CancelPreview preview={preview} reasonNeeded reason={reason} onReason={setReason} />
      <FormActions save="End hours" disabled={!ready || pending} onBack={onClose} danger />
    </form>
  );
}

export default EndHours;
