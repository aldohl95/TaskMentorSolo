import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { movePreviewQuery, mySlotsQuery } from '../api/queries.ts';
import { DAYS_OF_WEEK, SESSION_SCOPES, type DayOfWeek, type SessionScope, type SlotResponse } from '../api/schemas.ts';
import useSessionChange from '../api/useSessionChange.ts';
import availabilityService from '../services/availabilityService';
import { count, keptWithinTheHour, moveOutcome } from '../utils/bookingOutcome';
import { campusDate, campusTimeRange } from '../utils/campusTime';
import { dayName } from '../utils/dayName';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import { SCOPE_LABELS } from '../utils/sessionScopes';
import Field from './Field';
import FormActions from './FormActions';
import PreviewOutcome from './PreviewOutcome';

const weekdayOf = (isoWithOffset: string) =>
  DAYS_OF_WEEK[(new Date(`${isoWithOffset.slice(0, 10)}T00:00:00Z`).getUTCDay() + 6) % 7] ?? 'MONDAY';

interface MoveSessionsProps {
  slot: SlotResponse;
  onNotice: Notify;
  onClose: () => void;
}

function MoveSessions({ slot, onNotice, onClose }: MoveSessionsProps) {
  const [scope, setScope] = useState<SessionScope>('SESSION');
  const [date, setDate] = useState('');
  const [dayOfWeek, setDayOfWeek] = useState<DayOfWeek>(weekdayOf(slot.startsAt));
  const [startTime, setStartTime] = useState('');
  const where = scope === 'LATER' ? { dayOfWeek } : { date };
  const chosen = startTime !== '' && (scope === 'LATER' || date !== '');
  const preview = useQuery({ ...movePreviewQuery(slot.slotId, scope, where, startTime), enabled: chosen });
  const slots = useQuery(mySlotsQuery);
  const ready = chosen && preview.isSuccess && !preview.isFetching;

  const { submit, pending } = useSessionChange(
    () =>
      availabilityService.move(slot.slotId, {
        scope,
        date: scope === 'LATER' ? null : date,
        dayOfWeek: scope === 'LATER' ? dayOfWeek : null,
        startTime,
        seenBookingIds: preview.data?.bookingIds ?? []
      }),
    preview,
    { onNotice, onClose, failure: 'Failed to move the sessions', outcome: moveOutcome }
  );

  return (
    <form onSubmit={submit} className="w-full space-y-3 py-3">
      <Field label="Move">
        <select
          value={scope}
          onChange={(e) => setScope(SESSION_SCOPES.find((option) => option === e.target.value) ?? 'SESSION')}
          className={INPUT_CLASS}
        >
          {SESSION_SCOPES.map((option) => (
            <option key={option} value={option}>{SCOPE_LABELS[option]}</option>
          ))}
        </select>
      </Field>
      <div className="grid gap-3 grid-cols-[repeat(auto-fit,minmax(9.5rem,1fr))]">
        {scope === 'LATER' ? (
          <Field label="New day">
            <select
              value={dayOfWeek}
              onChange={(e) => setDayOfWeek(DAYS_OF_WEEK.find((day) => day === e.target.value) ?? dayOfWeek)}
              className={INPUT_CLASS}
            >
              {DAYS_OF_WEEK.map((day) => (
                <option key={day} value={day}>{dayName(day)}</option>
              ))}
            </select>
          </Field>
        ) : (
          <Field label="New date">
            <input type="date" value={date} onChange={(e) => setDate(e.target.value)} className={INPUT_CLASS} />
          </Field>
        )}
        <Field label="New start">
          <input type="time" value={startTime} onChange={(e) => setStartTime(e.target.value)} className={INPUT_CLASS} />
        </Field>
      </div>
      {chosen && (
        <PreviewOutcome preview={preview} what="the sessions this moves">
          {({ movedSessionIds, keptSessionIds, bookingIds }) => (
            <div className="space-y-2">
              <p className="font-semibold">{count(movedSessionIds.length, 'session')} will move.</p>
              {keptSessionIds.length > 0 && <p>{keptWithinTheHour(keptSessionIds.length)}</p>}
              {(slots.data ?? [])
                .filter(({ slotId }) => keptSessionIds.includes(slotId))
                .map((kept) => (
                  <p key={kept.slotId}>Stays where it is: {campusDate(kept.startsAt)}, {campusTimeRange(kept)}</p>
                ))}
              {bookingIds.length > 0 && (
                <p>{count(bookingIds.length, 'booking')} {bookingIds.length === 1 ? 'moves' : 'move'} with them.</p>
              )}
            </div>
          )}
        </PreviewOutcome>
      )}
      <FormActions save="Move sessions" disabled={!ready || pending} onBack={onClose} />
    </form>
  );
}

export default MoveSessions;
