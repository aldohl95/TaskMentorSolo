import type { UseQueryResult } from '@tanstack/react-query';
import { isAxiosError } from 'axios';
import type { SessionChangePreview } from '../api/schemas.ts';
import { count, keptWithinTheHour } from '../utils/bookingOutcome';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
import Field from './Field';
import Loaded from './Loaded';

interface CancelPreviewProps {
  preview: UseQueryResult<SessionChangePreview>;
  reasonNeeded: boolean;
  reason: string;
  onReason: (reason: string) => void;
}

const isRefused = (error: unknown) =>
  isAxiosError(error) && (error.response?.status === 400 || error.response?.status === 409);

function CancelPreview({ preview, reasonNeeded, reason, onReason }: CancelPreviewProps) {
  if (isRefused(preview.error)) {
    return <p role="alert" className="p-3 rounded bg-red-50 text-red-800">{getErrorMessage(preview.error)}</p>;
  }
  return (
    <Loaded query={preview} what="the sessions this changes">
      {({ cancelledSessionIds, keptSessionIds, bookingIds }) => (
        <div className="space-y-2">
          <p className="font-semibold">{count(cancelledSessionIds.length, 'session')} will be cancelled.</p>
          {keptSessionIds.length > 0 && <p>{keptWithinTheHour(keptSessionIds.length)}</p>}
          {bookingIds.length > 0 && <p>{count(bookingIds.length, 'booking')} will be cancelled.</p>}
          {reasonNeeded && (
            <Field label="Reason (your students will read this) *">
              <textarea
                rows={3}
                required
                maxLength={500}
                value={reason}
                onChange={(e) => onReason(e.target.value)}
                className={INPUT_CLASS}
              />
            </Field>
          )}
        </div>
      )}
    </Loaded>
  );
}

export default CancelPreview;
