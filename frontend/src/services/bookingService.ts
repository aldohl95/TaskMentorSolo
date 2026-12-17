import axios from 'axios';
import authHeader from '../utils/authHeader';
import type { BookingRequest, BookingResponse, OpenSlotResponse } from '../types/api.ts';

const API_URL = 'http://localhost:8080/api';

const getBookableSlots = async (mentorId: number) => {
  const response = await axios.get<OpenSlotResponse[]>(`${API_URL}/mentors/${mentorId}/slots`, {
    headers: authHeader()
  });
  return response.data;
};

const createBooking = async (bookingData: BookingRequest) => {
  const response = await axios.post<BookingResponse>(`${API_URL}/bookings`, bookingData, {
    headers: authHeader()
  });
  return response.data;
};

const cancelBooking = async (bookingId: number, reason: string) => {
  const response = await axios.post<BookingResponse>(`${API_URL}/bookings/${bookingId}/cancel`, reason ? { reason } : {}, {
    headers: authHeader()
  });
  return response.data;
};

const getMyBookingsAsStudent = async () => {
  const response = await axios.get<BookingResponse[]>(`${API_URL}/bookings/student`, {
    headers: authHeader()
  });
  return response.data;
};

const getMyBookingsAsMentor = async () => {
  const response = await axios.get<BookingResponse[]>(`${API_URL}/bookings/mentor`, {
    headers: authHeader()
  });
  return response.data;
};

const bookingService = {
  getBookableSlots,
  createBooking,
  cancelBooking,
  getMyBookingsAsStudent,
  getMyBookingsAsMentor
};

export default bookingService;
