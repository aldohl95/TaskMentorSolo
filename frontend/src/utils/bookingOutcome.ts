export const count = (amount: number, thing: string) => `${amount} ${thing}${amount === 1 ? '' : 's'}`;

export const bookingOutcome = ({ cancelledBookings, keptBookings }: { cancelledBookings: number; keptBookings: number }) =>
  [
    cancelledBookings > 0 && `${count(cancelledBookings, 'booking')} ${cancelledBookings === 1 ? 'was' : 'were'} cancelled.`,
    keptBookings > 0 && `${count(keptBookings, 'booking')} ${keptBookings === 1 ? 'goes' : 'go'} ahead as planned.`
  ].filter((sentence) => sentence !== false);
