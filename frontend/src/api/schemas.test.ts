import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  AuthResponseSchema,
  BookingResponseSchema,
  DropInsResponseSchema,
  MentorProfileResponseSchema,
  OwnMentorProfileResponseSchema,
  TutorDirectoryResponseSchema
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
  slotId: 7,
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
  cancelReason: null,
  canBookAgain: false,
  movedAt: null,
  overlapsBookingIds: []
};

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

test('reads a login and rejects an unknown role', () => {
  const login = { email: 'a@b.edu', role: 'STUDENT', roles: ['STUDENT'], userId: 7, emailVerified: true, expiresAt: '2026-12-24T10:00:00Z' };
  assert.equal(AuthResponseSchema.parse(login).userId, 7);
  assert.equal(AuthResponseSchema.safeParse({ ...login, role: 'OWNER' }).success, false);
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

const dropIn = { slotId: 8, startsAt: '2027-01-12T16:00:00-08:00', endsAt: '2027-01-12T18:00:00-08:00', mode: 'ONLINE', building: null,
  room: null, meetingLink: 'https://meet.example.com/mia', courses: [{ courseId: 50, subjectId: 40, subject: 'Math', number: '151' }] };

test('reads tutor cards with both kinds of time or neither, and rejects a drop-in without an end', () => {
  const nextOpen = { startsAt: '2027-01-12T14:00:00-08:00', coursesOnly: false, courses: [] };
  const directory = { tutors: [{ mentor, nextOpen, nextDropIn: dropIn }, { mentor, nextOpen: null, nextDropIn: null }], more: true };
  assert.equal(TutorDirectoryResponseSchema.parse(directory).tutors.length, 2);
  assert.equal(DropInsResponseSchema.parse({ dropIns: [dropIn], more: false }).dropIns[0]?.slotId, 8);
  assert.equal(DropInsResponseSchema.safeParse({ dropIns: [{ ...dropIn, endsAt: undefined }], more: false }).success, false);
});
