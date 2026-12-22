import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  AuthResponseSchema,
  BookingResponseSchema,
  MentorProfileResponseSchema,
  OpenSlotResponseSchema,
  OwnMentorProfileResponseSchema,
  SlotResponseSchema,
  type MentorId,
  type UserId
} from './schemas.ts';

const mentor = {
  mentorId: 3,
  userId: 17,
  firstName: 'Mia',
  lastName: 'Mentor',
  bio: null,
  standing: 'PROFESSIONAL',
  major: null,
  gradYear: null,
  department: null,
  roleTitle: 'Engineer',
  company: 'Acme',
  yrsExp: null,
  industries: null,
  expertise: null,
  photoUrl: null,
  tasks: [
    { taskId: 5, title: 'Resume Review', description: 'I will review your resume', duration: 30,
      category: 'RESUME_REVIEW', mentorId: 3, course: null }
  ]
};

const booking = {
  bookingId: 41,
  student: { studentId: 8, userId: 21, firstName: 'Sam', lastName: 'Student', bio: null, major: 'CS',
    gradYear: 2028, interests: null },
  mentor: { ...mentor, tasks: null },
  task: null,
  startsAt: '2027-01-12T14:00:00-08:00',
  endsAt: '2027-01-12T14:30:00-08:00',
  mode: 'ONLINE',
  building: null,
  room: null,
  meetingLink: 'https://meet.example.com/abc',
  mentorEmail: 'mia@example.com',
  studentEmail: 'sam@example.com',
  status: 'BOOKED',
  studentMsg: 'Hello!',
  cancelUntil: '2027-01-12T13:00:00-08:00',
  createdAt: '2027-01-05T09:00:00-08:00',
  cancelledAt: null,
  cancelledBy: null,
  cancelReason: null
};

test('reads a booking as the backend sends it', () => {
  const parsed = BookingResponseSchema.parse(booking);
  assert.equal(parsed.bookingId, 41);
  assert.equal(parsed.student.firstName, 'Sam');
  assert.equal(parsed.mentor.tasks, null);
});

test('reads a cancelled booking, including a student shown by name only', () => {
  const cancelled = {
    ...booking,
    student: { studentId: null, userId: null, firstName: 'Sam', lastName: 'Student', bio: null, major: null,
      gradYear: null, interests: null },
    status: 'CANCELLED',
    cancelledAt: '2027-01-06T10:00:00-08:00',
    cancelledBy: 'MENTOR',
    cancelReason: 'I am ill'
  };
  assert.equal(BookingResponseSchema.parse(cancelled).cancelledBy, 'MENTOR');
});

test('rejects a booking with an unknown status or a missing field', () => {
  assert.equal(BookingResponseSchema.safeParse({ ...booking, status: 'MAYBE' }).success, false);
  const withoutStart: Record<string, unknown> = { ...booking };
  delete withoutStart.startsAt;
  assert.equal(BookingResponseSchema.safeParse(withoutStart).success, false);
});

test('ignores fields it does not know, so the backend can add fields safely', () => {
  const parsed = BookingResponseSchema.parse({ ...booking, somethingNew: true });
  assert.equal('somethingNew' in parsed, false);
});

test('reads a mentor profile with its tasks, and rejects an unknown task category', () => {
  assert.equal(MentorProfileResponseSchema.parse(mentor).tasks?.[0]?.taskId, 5);
  const badTask = { ...mentor, tasks: [{ ...mentor.tasks[0], category: 'COOKING' }] };
  assert.equal(MentorProfileResponseSchema.safeParse(badTask).success, false);
});

test('reads slots for mentors and open times for students', () => {
  const slot = { slotId: 9, startsAt: '2027-01-12T14:00:00-08:00', endsAt: '2027-01-12T14:30:00-08:00', capacity: 3,
    bookedCount: 1, status: 'OPEN', mode: 'IN_PERSON', building: 'Baker Hall', room: '204', meetingLink: null,
    dropIn: false, checkInCode: null, coursesOnly: true, courses: [{ courseId: 1, subjectId: 2, subject: 'Math', number: '151' }] };
  assert.equal(SlotResponseSchema.parse(slot).bookedCount, 1);
  const open = { slotId: 9, startsAt: slot.startsAt, endsAt: slot.endsAt, seatsLeft: 2, mode: 'IN_PERSON',
    building: 'Baker Hall', room: '204', cancelUntil: '2027-01-12T12:00:00-08:00', coursesOnly: false, courses: [] };
  assert.equal(OpenSlotResponseSchema.parse(open).seatsLeft, 2);
});

test('reads a login and rejects an unknown role', () => {
  const login = { token: 'a.b.c', email: 'a@b.edu', role: 'STUDENT', roles: ['STUDENT'], userId: 7 };
  assert.equal(AuthResponseSchema.parse(login).userId, 7);
  assert.equal(AuthResponseSchema.safeParse({ ...login, role: 'OWNER' }).success, false);
});

test('gives each kind of ID its own type', () => {
  const parsed = MentorProfileResponseSchema.parse(mentor);
  const mentorId: MentorId = parsed.mentorId;
  const userId: UserId = parsed.userId;
  // @ts-expect-error a UserId is not a MentorId, even though both are numbers
  const mixedUp: MentorId = userId;
  assert.deepEqual([mentorId, userId, mixedUp], [3, 17, 17]);
});

test('a refusal or removal always has a reason, and nothing else does', () => {
  const accepts = (approvalStatus: string, refusalReason: string | null) =>
    OwnMentorProfileResponseSchema.safeParse({ ...mentor, approvalStatus, refusalReason }).success;
  assert.equal(accepts('REFUSED', 'Which company?'), true);
  assert.equal(accepts('WAITING', null), true);
  assert.equal(accepts('REMOVED', 'Complaints'), true);
  assert.equal(accepts('REFUSED', null), false);
  assert.equal(accepts('REMOVED', null), false);
  assert.equal(accepts('APPROVED', 'Which company?'), false);
});
