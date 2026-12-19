import type { CancelledBookings } from '../api/schemas.ts';

export interface ContactList {
  mentorName: string;
  course: string | null;
  cancelledBookings: CancelledBookings;
}
