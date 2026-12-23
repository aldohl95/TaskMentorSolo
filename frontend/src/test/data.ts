import {
  AdminMentorResponseSchema,
  AuthResponseSchema,
  BookingResponseSchema,
  MentorProfileResponseSchema,
  OpenSlotResponseSchema,
  OwnMentorProfileResponseSchema,
  OwnCourseResponseSchema,
  OwnStudentProfileResponseSchema,
  SlotResponseSchema,
  StudentProfileResponseSchema,
  SubjectResponseSchema,
  TaskResponseSchema,
  type CancelledBy,
  type Role
} from '../api/schemas.ts';

const base64Url = (value: object) =>
  btoa(JSON.stringify(value)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');

const secondsFromNow = (seconds: number) => Math.floor(Date.now() / 1000) + seconds;

interface LoginOptions {
  userId?: number;
  email?: string;
  lastsSeconds?: number;
  emailVerified?: boolean;
}

export const loginAs = (
  role: Role,
  { userId = 1, email = `${role.toLowerCase()}@test.example`, lastsSeconds = 3600, emailVerified = true }: LoginOptions = {}
) =>
  AuthResponseSchema.parse({
    token: `${base64Url({ alg: 'HS256' })}.${base64Url({ sub: email, exp: secondsFromNow(lastsSeconds) })}.signature`,
    email,
    role,
    roles: [role],
    userId,
    emailVerified
  });

export const task = TaskResponseSchema.parse({
  taskId: 5,
  title: 'Resume review',
  description: 'We read it together',
  duration: 30,
  category: 'RESUME_REVIEW',
  mentorId: 2,
  course: null
});

export const tutoringTask = TaskResponseSchema.parse({
  taskId: 6,
  title: 'Tutoring: Math 151',
  description: 'Help with Math 151',
  duration: 30,
  category: 'TUTORING',
  mentorId: 2,
  course: { courseId: 50, subjectId: 40, subject: 'Math', number: '151' }
});

export const subject = SubjectResponseSchema.parse({ subjectId: 40, name: 'Math', retired: false });

export const course = OwnCourseResponseSchema.parse({
  courseId: 50,
  subjectId: 40,
  subject: 'Math',
  number: '151',
  status: 'WAITING',
  reason: null,
  upcomingBookings: 0
});

export const mentor = MentorProfileResponseSchema.parse({
  mentorId: 2,
  userId: 20,
  firstName: 'Grace',
  lastName: 'Hopper',
  bio: 'Compilers',
  standing: 'PROFESSIONAL',
  major: null,
  gradYear: null,
  department: null,
  roleTitle: 'Engineer',
  company: 'Navy',
  yrsExp: '10',
  industries: 'Tech',
  expertise: 'COBOL',
  photoUrl: null,
  tasks: [task]
});

export const approvedMentor = OwnMentorProfileResponseSchema.parse({
  ...mentor,
  approvalStatus: 'APPROVED',
  refusalReason: null
});

export const waitingMentor = AdminMentorResponseSchema.parse({
  ...mentor,
  tasks: null,
  email: 'grace@test.example',
  approvalStatus: 'WAITING',
  refusalReason: null,
  submittedAt: '2026-12-19T18:00:00Z',
  courses: [],
  alsoStudent: false
});

export const student = StudentProfileResponseSchema.parse({
  studentId: 3,
  userId: 30,
  firstName: 'Ada',
  lastName: 'Lovelace',
  bio: 'Maths',
  major: 'Computing',
  gradYear: 2099,
  interests: 'Engines'
});

const session = {
  slotId: 7,
  startsAt: '2099-03-02T10:00:00-08:00',
  endsAt: '2099-03-02T10:30:00-08:00',
  mode: 'IN_PERSON',
  building: 'Science Hall',
  room: '101',
  meetingLink: null
};

export const slot = SlotResponseSchema.parse({ ...session, capacity: 2, bookedCount: 1, status: 'OPEN', dropIn: false,
  checkInCode: null, coursesOnly: false, courses: [],
  weeklyHours: { from: '10:00', to: '12:00', sessionMinutes: 30 } });

export const openSlot = OpenSlotResponseSchema.parse({
  ...session,
  seatsLeft: 1,
  cancelUntil: '2099-03-01T10:00:00-08:00',
  coursesOnly: false,
  courses: []
});

export const ownStudent = OwnStudentProfileResponseSchema.parse({ ...student, collegeId: null });

export const booking = BookingResponseSchema.parse({
  ...session,
  bookingId: 9,
  student,
  mentor,
  task,
  mentorEmail: 'grace@test.example',
  studentEmail: 'ada@test.example',
  status: 'BOOKED',
  studentMsg: null,
  cancelUntil: '2099-03-01T10:00:00-08:00',
  createdAt: '2026-01-01T10:00:00-08:00',
  cancelledAt: null,
  cancelledBy: null,
  cancelReason: null,
  canBookAgain: false,
  movedAt: null,
  overlapsBookingIds: []
});

export const cancelledBooking = (cancelledBy: CancelledBy) =>
  BookingResponseSchema.parse({
    ...booking,
    status: 'CANCELLED',
    cancelledAt: '2026-01-02T10:00:00-08:00',
    cancelledBy
  });
