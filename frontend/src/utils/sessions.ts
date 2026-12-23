import type { BookingResponse, SlotId, SlotResponse } from '../api/schemas.ts';
import { campusShortDate, campusTimeRange } from './campusTime';
import { courseNames } from './courseName';

const spaced = (code: string) => `${code.slice(0, 4)} ${code.slice(4)}`;

export const isPaused = ({ coursesOnly, courses }: Pick<SlotResponse, 'coursesOnly' | 'courses'>) =>
  coursesOnly && courses.length === 0;

export const checkInCode = (slot: SlotResponse) =>
  slot.checkInCode && !isPaused(slot) ? spaced(slot.checkInCode) : null;

const CHECK_IN_WINDOW_MS = 15 * 60_000;

export const checkInStillOpen = (slot: SlotResponse, now: number) => {
  const ended = now - Date.parse(slot.endsAt);
  return slot.status === 'OPEN' && slot.dropIn && ended >= 0 && ended <= CHECK_IN_WINDOW_MS;
};

export const isRunning = (slot: SlotResponse, now: number) => slot.status === 'OPEN' && Date.parse(slot.endsAt) > now;

export const someoneComes = (slot: SlotResponse) => slot.dropIn || slot.bookedCount > 0;

export const studentsIn = (slotId: SlotId, bookings: BookingResponse[]) =>
  bookings.filter((booking) => booking.slotId === slotId && booking.status === 'BOOKED');

const personAndTopic = (person: { firstName: string; lastName: string }, { task }: BookingResponse) =>
  `${person.firstName} ${person.lastName}${task ? `, ${task.title}` : ''}`;

export const studentAndTopic = (booking: BookingResponse) => personAndTopic(booking.student, booking);

export const mentorAndTopic = (booking: BookingResponse) => personAndTopic(booking.mentor, booking);

export const dropInName = ({ courses }: SlotResponse) =>
  courses.length > 0 ? `Drop-in, ${courseNames(courses)}` : 'Drop-in';

export const sessionLabel = (slot: SlotResponse, bookings: BookingResponse[]) => {
  if (slot.status === 'CANCELLED') return 'Cancelled';
  if (slot.dropIn) return 'Drop-in';
  if (slot.bookedCount === 0) return 'Open';
  const [only, ...others] = studentsIn(slot.slotId, bookings);
  return slot.capacity === 1 && only && others.length === 0
    ? `${only.student.firstName} ${only.student.lastName}`
    : `${slot.bookedCount} of ${slot.capacity} booked`;
};

export const sessionName = (slot: SlotResponse, bookings: BookingResponse[]) =>
  `${campusShortDate(slot.startsAt)}, ${campusTimeRange(slot)}. ${sessionLabel(slot, bookings)}`;

export const SESSION_COLORS = {
  booked: 'bg-plum text-white',
  open: 'bg-white text-plum border-[1.5px] border-dashed border-plum',
  dropIn: 'bg-peach text-ink',
  cancelled: 'bg-danger-soft text-danger line-through'
};

export const sessionColors = (slot: SlotResponse) => {
  if (slot.status === 'CANCELLED') return SESSION_COLORS.cancelled;
  if (slot.dropIn) return SESSION_COLORS.dropIn;
  return slot.bookedCount > 0 ? SESSION_COLORS.booked : SESSION_COLORS.open;
};
