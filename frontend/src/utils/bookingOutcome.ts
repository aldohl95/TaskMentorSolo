import type { MoveResponse } from '../api/schemas.ts';

export const count = (amount: number, thing: string) => `${amount} ${thing}${amount === 1 ? '' : 's'}`;

export const bookingsCancelled = (amount: number) =>
  `${count(amount, 'booking')} ${amount === 1 ? 'was' : 'were'} cancelled.`;

export const keptWithinTheHour = (amount: number) =>
  `${count(amount, 'session')} starting within the hour ${amount === 1 ? 'stays' : 'stay'}.`;

export const bookingOutcome = ({ cancelledBookings, keptBookings }: { cancelledBookings: number; keptBookings: number }) =>
  [
    cancelledBookings > 0 && bookingsCancelled(cancelledBookings),
    keptBookings > 0 && `${count(keptBookings, 'booking')} ${keptBookings === 1 ? 'goes' : 'go'} ahead as planned.`
  ].filter((sentence) => sentence !== false);

export const sessionChangeOutcome = ({
  cancelledSessions,
  keptSessions,
  cancelledBookings
}: {
  cancelledSessions: number;
  keptSessions: number;
  cancelledBookings: number;
}) =>
  [
    `${count(cancelledSessions, 'session')} cancelled.`,
    cancelledBookings > 0 && bookingsCancelled(cancelledBookings),
    keptSessions > 0 && keptWithinTheHour(keptSessions)
  ]
    .filter((sentence) => sentence !== false)
    .join(' ');

export const moveOutcome = ({ movedSessions, keptSessions }: MoveResponse) =>
  [`${count(movedSessions, 'session')} moved.`, keptSessions > 0 && keptWithinTheHour(keptSessions)]
    .filter((sentence) => sentence !== false)
    .join(' ');
