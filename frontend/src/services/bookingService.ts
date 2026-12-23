import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  BookingResponseSchema,
  DropInsResponseSchema,
  OpenSlotResponseSchema,
  type BookingId,
  type BookingRequest,
  type MentorId
} from '../api/schemas.ts';

const bookingService = {
  getBookableSlots: (mentorId: MentorId) => api.get(`/mentors/${mentorId}/slots`, z.array(OpenSlotResponseSchema)),
  getDropIns: (mentorId: MentorId) => api.get(`/mentors/${mentorId}/drop-ins`, DropInsResponseSchema),
  createBooking: (booking: BookingRequest) => api.post('/bookings', booking, BookingResponseSchema),
  cancelBooking: (bookingId: BookingId, reason: string) =>
    api.post(`/bookings/${bookingId}/cancel`, reason ? { reason } : {}, BookingResponseSchema),
  getMyBookingsAsStudent: () => api.get('/bookings/student', z.array(BookingResponseSchema)),
  getMyBookingsAsMentor: () => api.get('/bookings/mentor', z.array(BookingResponseSchema))
};

export default bookingService;
