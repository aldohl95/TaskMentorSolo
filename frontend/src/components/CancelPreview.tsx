import type { UseQueryResult } from '@tanstack/react-query';
import type { SessionChangePreview } from '../api/schemas.ts';
import { count, keptWithinTheHour } from '../utils/bookingOutcome';
import { INPUT_CLASS } from '../utils/inputClass';
import Field from './Field';
import PreviewOutcome from './PreviewOutcome';

interface CancelPreviewProps {
  preview: UseQueryResult<SessionChangePreview>;
  reasonNeeded: boolean;
  reason: string;
  onReason: (reason: string) => void;
}

function CancelPreview({ preview, reasonNeeded, reason, onReason }: CancelPreviewProps) {
  return (
    <PreviewOutcome preview={preview} what="the sessions this changes">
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
    </PreviewOutcome>
  );
}

export default CancelPreview;
