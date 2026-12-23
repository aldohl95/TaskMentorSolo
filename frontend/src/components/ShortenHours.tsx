import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { shortenPreviewQuery } from '../api/queries.ts';
import { SHORTEN_SCOPES, type ShortenScope, type SlotResponse } from '../api/schemas.ts';
import useSessionChange from '../api/useSessionChange.ts';
import availabilityService from '../services/availabilityService';
import { clockTimeLabel } from '../utils/campusTime';
import { sessionEdges, toMinutes } from '../utils/clockTime';
import { INPUT_CLASS } from '../utils/inputClass';
import { sessionChangeOutcome } from '../utils/bookingOutcome';
import type { Notify } from '../utils/notice';
import { SCOPE_LABELS } from '../utils/sessionScopes';
import CancelPreview from './CancelPreview';
import Field from './Field';
import FormActions from './FormActions';
import { BAD_NOTICE } from '../utils/styles';

interface ShortenHoursProps {
  slot: SlotResponse;
  onNotice: Notify;
  onClose: () => void;
}

function ShortenHours({ slot, onNotice, onClose }: ShortenHoursProps) {
  const hours = slot.weeklyHours;
  const edges = sessionEdges(hours);
  const [scope, setScope] = useState<ShortenScope>('DAY');
  const [from, setFrom] = useState(hours.from);
  const [to, setTo] = useState(hours.to);
  const [reason, setReason] = useState('');
  const changed = from !== hours.from || to !== hours.to;
  const inOrder = toMinutes(from) < toMinutes(to);
  const preview = useQuery({ ...shortenPreviewQuery(slot.slotId, scope, from, to), enabled: changed && inOrder });
  const bookingIds = preview.data?.bookingIds ?? [];
  const reasonNeeded = bookingIds.length > 0;
  const ready =
    changed && inOrder && preview.isSuccess && !preview.isFetching && (!reasonNeeded || reason.trim() !== '');

  const { submit, pending } = useSessionChange(
    () =>
      availabilityService.shorten(slot.slotId, {
        scope,
        startTime: from,
        endTime: to,
        seenBookingIds: bookingIds,
        cancelReason: reasonNeeded ? reason.trim() : null
      }),
    preview,
    { onNotice, onClose, failure: 'Failed to shorten the hours', outcome: sessionChangeOutcome }
  );

  return (
    <form onSubmit={submit} className="w-full space-y-3 py-3">
      <Field label="Change">
        <select
          value={scope}
          onChange={(e) => setScope(SHORTEN_SCOPES.find((option) => option === e.target.value) ?? 'DAY')}
          className={INPUT_CLASS}
        >
          {SHORTEN_SCOPES.map((option) => (
            <option key={option} value={option}>{SCOPE_LABELS[option]}</option>
          ))}
        </select>
      </Field>
      <div className="grid gap-3 grid-cols-[repeat(auto-fit,minmax(9.5rem,1fr))]">
        <Field label="New start">
          <select value={from} onChange={(e) => setFrom(e.target.value)} className={INPUT_CLASS}>
            {edges.slice(0, -1).map((edge) => (
              <option key={edge} value={edge}>{clockTimeLabel(edge)}</option>
            ))}
          </select>
        </Field>
        <Field label="New end">
          <select value={to} onChange={(e) => setTo(e.target.value)} className={INPUT_CLASS}>
            {edges.slice(1).map((edge) => (
              <option key={edge} value={edge}>{clockTimeLabel(edge)}</option>
            ))}
          </select>
        </Field>
      </div>
      {!changed && <p className="text-mauve">Choose new times to see what changes.</p>}
      {changed && !inOrder && <p role="alert" className={BAD_NOTICE}>End time must be after start time</p>}
      {changed && inOrder && (
        <CancelPreview preview={preview} reasonNeeded={reasonNeeded} reason={reason} onReason={setReason} />
      )}
      <FormActions save="Shorten hours" disabled={!ready || pending} onBack={onClose} />
    </form>
  );
}

export default ShortenHours;
