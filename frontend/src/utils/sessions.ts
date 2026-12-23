import type { BookingResponse, SlotId, SlotResponse } from '../api/schemas.ts';
import { courseNames } from './courseName';

const spaced = (code: string) => `${code.slice(0, 4)} ${code.slice(4)}`;

export const isPaused = ({ coursesOnly, courses }: Pick<SlotResponse, 'coursesOnly' | 'courses'>) =>
  coursesOnly && courses.length === 0;

export const checkInCode = (slot: SlotResponse) =>
  slot.checkInCode && !isPaused(slot) ? spaced(slot.checkInCode) : null;

export const isRunning = (slot: SlotResponse, now: number) => slot.status === 'OPEN' && Date.parse(slot.endsAt) > now;

export const someoneComes = (slot: SlotResponse) => slot.dropIn || slot.bookedCount > 0;

export const studentsIn = (slotId: SlotId, bookings: BookingResponse[]) =>
  bookings.filter((booking) => booking.slotId === slotId && booking.status === 'BOOKED');

export const studentAndTopic = ({ student, task }: BookingResponse) =>
  `${student.firstName} ${student.lastName}${task ? `, ${task.title}` : ''}`;

export const dropInName = ({ courses }: SlotResponse) =>
  courses.length > 0 ? `Drop-in, ${courseNames(courses)}` : 'Drop-in';
