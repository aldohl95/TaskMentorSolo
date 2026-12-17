export const ROLES = ['STUDENT', 'MENTOR', 'ADMIN'] as const;
export type Role = (typeof ROLES)[number];
export const isRole = (value: unknown): value is Role => ROLES.some((role) => role === value);

export type MeetingMode = 'ONLINE' | 'IN_PERSON';
export type SlotStatus = 'OPEN' | 'CANCELLED';
export type BookingStatus = 'BOOKED' | 'CANCELLED';
export type CancelledBy = 'STUDENT' | 'MENTOR';
export const CATEGORIES = ['RESUME_REVIEW', 'MOCK_INTERVIEW', 'CAREER_ADVICE'] as const;
export type Category = (typeof CATEGORIES)[number];
export const isCategory = (value: unknown): value is Category => CATEGORIES.some((category) => category === value);

export type DayOfWeek = 'MONDAY' | 'TUESDAY' | 'WEDNESDAY' | 'THURSDAY' | 'FRIDAY' | 'SATURDAY' | 'SUNDAY';

export interface AuthResponse {
  token: string;
  email: string;
  role: Role;
  roles: Role[];
  userId: number;
}

export interface TaskResponse {
  taskId: number;
  title: string;
  description: string;
  duration: number;
  category: Category;
  mentorId: number;
}

export interface TaskRequest {
  title: string;
  description: string;
  duration: number;
  category: Category;
}

export interface MentorProfileResponse {
  mentorId: number;
  userId: number;
  firstName: string;
  lastName: string;
  bio: string | null;
  roleTitle: string;
  company: string;
  yrsExp: string | null;
  industries: string | null;
  expertise: string | null;
  photoUrl: string | null;
  tasks: TaskResponse[] | null;
}

export interface MentorProfileRequest {
  firstName: string;
  lastName: string;
  bio: string;
  roleTitle: string;
  company: string;
  yrsExp: string;
  industries: string;
  expertise: string;
  photoUrl: string;
}

export interface StudentProfileResponse {
  studentId: number | null;
  userId: number | null;
  firstName: string;
  lastName: string;
  bio: string | null;
  major: string | null;
  gradYear: number | null;
  interests: string | null;
}

export interface StudentProfileRequest {
  firstName: string;
  lastName: string;
  bio: string;
  major: string;
  gradYear: number | string;
  interests: string;
}

export interface SlotResponse {
  slotId: number;
  startsAt: string;
  endsAt: string;
  capacity: number;
  bookedCount: number;
  status: SlotStatus;
  mode: MeetingMode;
  building: string | null;
  room: string | null;
  meetingLink: string | null;
}

export interface OpenSlotResponse {
  slotId: number;
  startsAt: string;
  endsAt: string;
  seatsLeft: number;
  mode: MeetingMode;
  building: string | null;
  room: string | null;
  cancelUntil: string;
}

export interface AvailabilityRuleRequest {
  dayOfWeek: DayOfWeek;
  startTime: string;
  endTime: string;
  startDate: string;
  endDate: string;
  slotMinutes: number;
  capacity: number;
  mode: MeetingMode;
  building: string;
  room: string;
  meetingLink: string;
}

export interface AvailabilityRuleResponse {
  ruleId: number;
  slots: SlotResponse[];
}

export interface BookingRequest {
  slotId: number;
  taskId: number | null;
  studentMsg: string | null;
}

export interface BookingResponse {
  bookingId: number;
  student: StudentProfileResponse;
  mentor: MentorProfileResponse;
  task: TaskResponse | null;
  startsAt: string;
  endsAt: string;
  mode: MeetingMode;
  building: string | null;
  room: string | null;
  meetingLink: string | null;
  mentorEmail: string | null;
  studentEmail: string | null;
  status: BookingStatus;
  studentMsg: string | null;
  cancelUntil: string;
  createdAt: string;
  cancelledAt: string | null;
  cancelledBy: CancelledBy | null;
  cancelReason: string | null;
}

export interface MentorSearchParams {
  keyword?: string;
  industry?: string;
  expertise?: string;
}
