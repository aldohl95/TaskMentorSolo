import { z } from 'zod';

// The Content-Security-Policy blocks the code zod would generate to run faster.
z.config({ jitless: true });

const id = <Brand extends string>() => z.number().int().brand<Brand>();

export const UserIdSchema = id<'UserId'>();
export const StudentIdSchema = id<'StudentId'>();
export const MentorIdSchema = id<'MentorId'>();
export const TaskIdSchema = id<'TaskId'>();
export const SlotIdSchema = id<'SlotId'>();
export const BookingIdSchema = id<'BookingId'>();
export const RuleIdSchema = id<'RuleId'>();
export const AllowedEmailIdSchema = id<'AllowedEmailId'>();
export const SubjectIdSchema = id<'SubjectId'>();
export const CourseIdSchema = id<'CourseId'>();

export type UserId = z.infer<typeof UserIdSchema>;
export type StudentId = z.infer<typeof StudentIdSchema>;
export type MentorId = z.infer<typeof MentorIdSchema>;
export type TaskId = z.infer<typeof TaskIdSchema>;
export type SlotId = z.infer<typeof SlotIdSchema>;
export type BookingId = z.infer<typeof BookingIdSchema>;
export type SubjectId = z.infer<typeof SubjectIdSchema>;
export type CourseId = z.infer<typeof CourseIdSchema>;

export const RoleSchema = z.enum(['STUDENT', 'MENTOR', 'ADMIN']);
export const CategorySchema = z.enum(['RESUME_REVIEW', 'MOCK_INTERVIEW', 'CAREER_ADVICE', 'TUTORING', 'OFFICE_HOURS']);
export const MeetingModeSchema = z.enum(['ONLINE', 'IN_PERSON']);
export const SlotStatusSchema = z.enum(['OPEN', 'CANCELLED']);
export const StandingSchema = z.enum(['STUDENT', 'PROFESSOR', 'PROFESSIONAL']);
export const BookingStatusSchema = z.enum(['BOOKED', 'CANCELLED']);
export const CancelledBySchema = z.enum(['STUDENT', 'MENTOR', 'ADMIN']);
export const DAYS_OF_WEEK = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'] as const;

export const DayOfWeekSchema = z.enum(DAYS_OF_WEEK);

export type Role = z.infer<typeof RoleSchema>;
export type Category = z.infer<typeof CategorySchema>;
export type MeetingMode = z.infer<typeof MeetingModeSchema>;
export type Standing = z.infer<typeof StandingSchema>;
export type ApprovalStatus = z.infer<typeof ApprovalSchema>['approvalStatus'];
export type BookingStatus = z.infer<typeof BookingStatusSchema>;
export type CancelledBy = z.infer<typeof CancelledBySchema>;
export type DayOfWeek = z.infer<typeof DayOfWeekSchema>;

export const isCategory = (value: unknown): value is Category => CategorySchema.safeParse(value).success;

export const AuthResponseSchema = z.object({
  email: z.string(),
  role: RoleSchema,
  roles: z.array(RoleSchema),
  userId: UserIdSchema,
  emailVerified: z.boolean(),
  expiresAt: z.iso.datetime()
});

export const VerifyEmailResponseSchema = z.object({ result: z.enum(['VERIFIED', 'ALREADY_VERIFIED']) });

export const EmailVerificationSchema = z.object({ verified: z.boolean() });

const CourseTagSchema = z.object({
  courseId: CourseIdSchema,
  subjectId: SubjectIdSchema,
  subject: z.string(),
  number: z.string()
});

export const TaskResponseSchema = z.object({
  taskId: TaskIdSchema,
  title: z.string(),
  description: z.string(),
  duration: z.number(),
  category: CategorySchema,
  mentorId: MentorIdSchema,
  course: CourseTagSchema.nullable()
});

export const SubjectResponseSchema = z.object({
  subjectId: SubjectIdSchema,
  name: z.string(),
  retired: z.boolean()
});

export const TutoredSubjectResponseSchema = z.object({
  subjectId: SubjectIdSchema,
  name: z.string(),
  courseNumbers: z.array(z.string())
});

const CourseStatusSchema = z.discriminatedUnion('status', [
  z.object({ status: z.literal('WAITING'), reason: z.null() }),
  z.object({ status: z.literal('APPROVED'), reason: z.null() }),
  z.object({ status: z.literal('REFUSED'), reason: z.string() }),
  z.object({ status: z.literal('WITHDRAWN'), reason: z.string() }),
  z.object({ status: z.literal('DROPPED'), reason: z.null() })
]);

export const CourseResponseSchema = CourseTagSchema.and(CourseStatusSchema);

export const OwnCourseResponseSchema = CourseTagSchema.extend({ upcomingBookings: z.number() }).and(CourseStatusSchema);

export const DroppedCourseResponseSchema = z.object({ cancelledBookings: z.number(), keptBookings: z.number() });

export const MentorProfileResponseSchema = z.object({
  mentorId: MentorIdSchema,
  userId: UserIdSchema,
  firstName: z.string(),
  lastName: z.string(),
  bio: z.string().nullable(),
  standing: StandingSchema,
  major: z.string().nullable(),
  gradYear: z.number().nullable(),
  department: z.string().nullable(),
  roleTitle: z.string().nullable(),
  company: z.string().nullable(),
  yrsExp: z.string().nullable(),
  industries: z.string().nullable(),
  expertise: z.string().nullable(),
  tasks: z.array(TaskResponseSchema).nullable()
});

const ApprovalSchema = z.discriminatedUnion('approvalStatus', [
  z.object({ approvalStatus: z.literal('WAITING'), refusalReason: z.null() }),
  z.object({ approvalStatus: z.literal('APPROVED'), refusalReason: z.null() }),
  z.object({ approvalStatus: z.literal('REFUSED'), refusalReason: z.string() }),
  z.object({ approvalStatus: z.literal('REMOVED'), refusalReason: z.string() })
]);

export const OwnMentorProfileResponseSchema = MentorProfileResponseSchema.and(ApprovalSchema);

export const AdminMentorResponseSchema = MentorProfileResponseSchema.extend({
  email: z.string(),
  submittedAt: z.string(),
  courses: z.array(CourseResponseSchema),
  alsoStudent: z.boolean()
}).and(ApprovalSchema);

export const AdminCourseResponseSchema = CourseTagSchema.extend({
  mentor: MentorProfileResponseSchema,
  email: z.string(),
  requestedAt: z.string(),
  approvedTutors: z.number()
});

const CancelledBookingsSchema = z.array(
  z.object({
    bookingId: BookingIdSchema,
    firstName: z.string(),
    lastName: z.string(),
    email: z.string(),
    startsAt: z.string(),
    endsAt: z.string()
  })
);

export const RemovedMentorResponseSchema = z.object({
  mentor: AdminMentorResponseSchema,
  cancelledBookings: CancelledBookingsSchema
});

export const WithdrawnCourseResponseSchema = z.object({ cancelledBookings: CancelledBookingsSchema });

export const StudentProfileResponseSchema = z.object({
  studentId: StudentIdSchema.nullable(),
  userId: UserIdSchema.nullable(),
  firstName: z.string(),
  lastName: z.string(),
  bio: z.string().nullable(),
  major: z.string().nullable(),
  gradYear: z.number().nullable(),
  interests: z.string().nullable()
});

export const OwnStudentProfileResponseSchema = StudentProfileResponseSchema.extend({ collegeId: z.string().nullable() });

const ClockTimeSchema = z.string().regex(/^\d{2}:\d{2}$/);

const WeeklyHoursSchema = z.object({
  from: ClockTimeSchema,
  to: ClockTimeSchema,
  sessionMinutes: z.number()
});

export const SlotResponseSchema = z.object({
  slotId: SlotIdSchema,
  startsAt: z.string(),
  endsAt: z.string(),
  capacity: z.number(),
  bookedCount: z.number(),
  status: SlotStatusSchema,
  mode: MeetingModeSchema,
  building: z.string().nullable(),
  room: z.string().nullable(),
  meetingLink: z.string().nullable(),
  dropIn: z.boolean(),
  checkInCode: z.string().nullable(),
  coursesOnly: z.boolean(),
  courses: z.array(CourseTagSchema),
  weeklyHours: WeeklyHoursSchema
});

export const OpenSlotResponseSchema = z.object({
  slotId: SlotIdSchema,
  startsAt: z.string(),
  endsAt: z.string(),
  seatsLeft: z.number(),
  mode: MeetingModeSchema,
  building: z.string().nullable(),
  room: z.string().nullable(),
  cancelUntil: z.string(),
  coursesOnly: z.boolean(),
  courses: z.array(CourseTagSchema)
});

const NextOpenResponseSchema = z.object({
  startsAt: z.string(),
  coursesOnly: z.boolean(),
  courses: z.array(CourseTagSchema)
});

const DropInResponseSchema = z.object({
  slotId: SlotIdSchema,
  startsAt: z.string(),
  endsAt: z.string(),
  mode: MeetingModeSchema,
  building: z.string().nullable(),
  room: z.string().nullable(),
  meetingLink: z.string().nullable(),
  courses: z.array(CourseTagSchema)
});

const TutorCardResponseSchema = z.object({
  mentor: MentorProfileResponseSchema,
  nextOpen: NextOpenResponseSchema.nullable(),
  nextDropIn: DropInResponseSchema.nullable()
});

export const TutorDirectoryResponseSchema = z.object({
  tutors: z.array(TutorCardResponseSchema),
  more: z.boolean()
});

export const DropInsResponseSchema = z.object({
  dropIns: z.array(DropInResponseSchema),
  more: z.boolean()
});

export const UncoveredBookingsResponseSchema = z.object({
  bookingIds: z.array(BookingIdSchema),
  tooSoonToCancel: z.number()
});

export const SessionChangePreviewSchema = z.object({
  cancelledSessionIds: z.array(SlotIdSchema),
  keptSessionIds: z.array(SlotIdSchema),
  bookingIds: z.array(BookingIdSchema)
});

export const SessionChangeResponseSchema = z.object({
  cancelledSessions: z.number(),
  keptSessions: z.number(),
  cancelledBookings: z.number()
});

export const MovePreviewSchema = z.object({
  movedSessionIds: z.array(SlotIdSchema),
  keptSessionIds: z.array(SlotIdSchema),
  bookingIds: z.array(BookingIdSchema)
});

export const MoveResponseSchema = z.object({
  movedSessions: z.number(),
  keptSessions: z.number(),
  movedBookings: z.number()
});

export const SessionTopicsResponseSchema = z.object({
  changedSessions: z.number(),
  cancelledBookings: z.number(),
  keptBookings: z.number()
});

export const AttendanceIdSchema = id<'AttendanceId'>();

export const HourLogIdSchema = id<'HourLogId'>();
const AttendanceStatusSchema = z.enum(['WAITING', 'CONFIRMED', 'DISPUTED', 'ADMIN_CONFIRMED', 'REJECTED']);
const AttendanceSourceSchema = z.enum(['BOOKING', 'CHECK_IN']);
const HourLogStatusSchema = z.enum(['LOGGED', 'ADMIN_CONFIRMED', 'REJECTED']);

export const CheckInResponseSchema = z.object({
  attendanceId: AttendanceIdSchema,
  slotId: SlotIdSchema,
  startsAt: z.string(),
  endsAt: z.string(),
  mentorName: z.string(),
  status: AttendanceStatusSchema
});

export const HourLogResponseSchema = z.object({
  hourLogId: HourLogIdSchema,
  slotId: SlotIdSchema,
  minutes: z.number(),
  walkIns: z.number(),
  status: HourLogStatusSchema,
  reason: z.string().nullable(),
  attendees: z.array(z.object({
    attendanceId: AttendanceIdSchema,
    bookingId: BookingIdSchema.nullable(),
    studentName: z.string(),
    source: AttendanceSourceSchema,
    status: AttendanceStatusSchema,
    reason: z.string().nullable()
  })),
  changes: z.array(z.object({
    kind: z.enum(['LOGGED', 'MINUTES', 'WALK_INS', 'ADDED', 'REMOVED', 'CONFIRMED', 'DISPUTED', 'ADMIN_CONFIRMED',
      'REJECTED']),
    studentName: z.string().nullable(),
    oldValue: z.number().nullable(),
    newValue: z.number().nullable(),
    changedAt: z.string()
  }))
});

export const LoggableSessionResponseSchema = z.object({
  slotId: SlotIdSchema,
  startsAt: z.string(),
  endsAt: z.string(),
  dropIn: z.boolean(),
  lengthMinutes: z.number(),
  logClosesAt: z.string(),
  open: z.boolean(),
  students: z.array(z.object({ bookingId: BookingIdSchema, studentName: z.string() })),
  checkIns: HourLogResponseSchema.shape.attendees,
  log: HourLogResponseSchema.nullable()
});

export const MyAttendanceResponseSchema = z.object({
  attendanceId: AttendanceIdSchema,
  slotId: SlotIdSchema,
  startsAt: z.string(),
  endsAt: z.string(),
  mentorName: z.string(),
  minutes: z.number().nullable(),
  source: AttendanceSourceSchema,
  status: AttendanceStatusSchema,
  waitingForAdmin: z.boolean(),
  reason: z.string().nullable()
});

export const AdminAttendanceResponseSchema = z.object({
  attendanceId: AttendanceIdSchema,
  slotId: SlotIdSchema,
  startsAt: z.string(),
  endsAt: z.string(),
  mentorName: z.string(),
  studentName: z.string(),
  collegeId: z.string().nullable(),
  minutes: z.number().nullable(),
  status: AttendanceStatusSchema,
  reason: z.string().nullable()
});

export const AdminSessionResponseSchema = z.object({
  hourLogId: HourLogIdSchema,
  slotId: SlotIdSchema,
  startsAt: z.string(),
  endsAt: z.string(),
  mentorName: z.string(),
  dropIn: z.boolean(),
  minutes: z.number(),
  walkIns: z.number(),
  status: HourLogStatusSchema,
  reason: z.string().nullable()
});

export const ToSettleResponseSchema = z.object({
  rows: z.array(AdminAttendanceResponseSchema),
  sessions: z.array(AdminSessionResponseSchema)
});

const ReportRowStatusSchema = z.enum([...AttendanceStatusSchema.options, 'UNVERIFIED']);

export const HoursReportRowSchema = z.object({
  slotId: SlotIdSchema,
  kind: z.enum(['STUDENT', 'NOBODY_CAME', 'NO_CHECK_INS', 'WALK_INS']),
  startsAt: z.string(),
  endsAt: z.string(),
  tutorName: z.string(),
  course: z.string().nullable(),
  studentName: z.string().nullable(),
  collegeId: z.string().nullable(),
  minutes: z.number(),
  walkIns: z.number().nullable(),
  status: ReportRowStatusSchema,
  counted: z.boolean()
});

export const HoursReportResponseSchema = z.object({
  from: z.string(),
  to: z.string(),
  rows: z.array(HoursReportRowSchema),
  studentMinutes: z.number(),
  tutorMinutes: z.number()
});

export const HelpResponseSchema = z.object({ supportEmail: z.string() });

export const AllowedEmailResponseSchema = z.object({
  allowedEmailId: AllowedEmailIdSchema,
  email: z.string(),
  addedAt: z.string(),
  signedUp: z.boolean()
});

export const AdminStudentResponseSchema = z.object({
  studentId: StudentIdSchema,
  firstName: z.string().nullable(),
  lastName: z.string().nullable(),
  email: z.string(),
  collegeId: z.string().nullable(),
  changes: z.array(z.object({
    oldId: z.string().nullable(),
    newId: z.string(),
    reason: z.string(),
    changedAt: z.string()
  }))
});

export const AvailabilityRuleResponseSchema = z.object({
  ruleId: RuleIdSchema,
  slots: z.array(SlotResponseSchema)
});

export const BookingResponseSchema = z.object({
  bookingId: BookingIdSchema,
  slotId: SlotIdSchema,
  student: StudentProfileResponseSchema,
  mentor: MentorProfileResponseSchema,
  task: TaskResponseSchema.nullable(),
  startsAt: z.string(),
  endsAt: z.string(),
  mode: MeetingModeSchema,
  building: z.string().nullable(),
  room: z.string().nullable(),
  meetingLink: z.string().nullable(),
  mentorEmail: z.string().nullable(),
  studentEmail: z.string().nullable(),
  status: BookingStatusSchema,
  studentMsg: z.string().nullable(),
  cancelUntil: z.string(),
  createdAt: z.string(),
  cancelledAt: z.string().nullable(),
  cancelledBy: CancelledBySchema.nullable(),
  cancelReason: z.string().nullable(),
  canBookAgain: z.boolean(),
  movedAt: z.string().nullable(),
  overlapsBookingIds: z.array(BookingIdSchema)
});

export type VerifyEmailResult = z.infer<typeof VerifyEmailResponseSchema>['result'];
export type AuthResponse = z.infer<typeof AuthResponseSchema>;
export type TaskResponse = z.infer<typeof TaskResponseSchema>;
export type MentorProfileResponse = z.infer<typeof MentorProfileResponseSchema>;
export type OwnMentorProfileResponse = z.infer<typeof OwnMentorProfileResponseSchema>;
export type AdminMentorResponse = z.infer<typeof AdminMentorResponseSchema>;
export type RemovedMentorResponse = z.infer<typeof RemovedMentorResponseSchema>;
export type CancelledBookings = z.infer<typeof CancelledBookingsSchema>;
export type CourseTag = z.infer<typeof CourseTagSchema>;
export type SubjectResponse = z.infer<typeof SubjectResponseSchema>;
export type CourseResponse = z.infer<typeof CourseResponseSchema>;
export type OwnCourseResponse = z.infer<typeof OwnCourseResponseSchema>;
export type AdminCourseResponse = z.infer<typeof AdminCourseResponseSchema>;
export type DroppedCourseResponse = z.infer<typeof DroppedCourseResponseSchema>;
export type StudentProfileResponse = z.infer<typeof StudentProfileResponseSchema>;
export type OwnStudentProfileResponse = z.infer<typeof OwnStudentProfileResponseSchema>;
export type SlotResponse = z.infer<typeof SlotResponseSchema>;
export type WeeklyHours = z.infer<typeof WeeklyHoursSchema>;
export type SessionChangePreview = z.infer<typeof SessionChangePreviewSchema>;
export type SessionChangeResponse = z.infer<typeof SessionChangeResponseSchema>;
export type MovePreview = z.infer<typeof MovePreviewSchema>;
export type MoveResponse = z.infer<typeof MoveResponseSchema>;
export type OpenSlotResponse = z.infer<typeof OpenSlotResponseSchema>;
export type DropInResponse = z.infer<typeof DropInResponseSchema>;
export type TutorCardResponse = z.infer<typeof TutorCardResponseSchema>;
export type AvailabilityRuleResponse = z.infer<typeof AvailabilityRuleResponseSchema>;
export type BookingResponse = z.infer<typeof BookingResponseSchema>;
export type AttendanceId = z.infer<typeof AttendanceIdSchema>;
export type HourLogId = z.infer<typeof HourLogIdSchema>;
export type HourLogResponse = z.infer<typeof HourLogResponseSchema>;
export type LoggableSessionResponse = z.infer<typeof LoggableSessionResponseSchema>;
export type MyAttendanceResponse = z.infer<typeof MyAttendanceResponseSchema>;
export type AdminAttendanceResponse = z.infer<typeof AdminAttendanceResponseSchema>;
export type AdminSessionResponse = z.infer<typeof AdminSessionResponseSchema>;
export type AllowedEmailResponse = z.infer<typeof AllowedEmailResponseSchema>;
export type AllowedEmailId = z.infer<typeof AllowedEmailIdSchema>;
export type AdminStudentResponse = z.infer<typeof AdminStudentResponseSchema>;
export type HoursReportResponse = z.infer<typeof HoursReportResponseSchema>;
export type HoursReportRow = z.infer<typeof HoursReportRowSchema>;

export interface TaskRequest {
  title: string;
  description: string;
  duration: number;
  category: Category;
}

export interface MentorProfileRequest {
  firstName: string;
  lastName: string;
  bio: string;
  standing: Standing;
  major: string;
  gradYear: number | string;
  department: string;
  roleTitle: string;
  company: string;
  yrsExp: string;
  industries: string;
  expertise: string;
  refusalReasonSeen: string | null;
}

export interface StudentProfileRequest {
  firstName: string;
  lastName: string;
  bio: string;
  major: string;
  gradYear: number | string;
  interests: string;
  collegeId: string;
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
  courseIds: CourseId[] | null;
  dropIn: boolean;
}

export const SESSION_SCOPES = ['SESSION', 'DAY', 'LATER'] as const;

export type SessionScope = (typeof SESSION_SCOPES)[number];

export interface SessionTopicsRequest {
  scope: SessionScope;
  courseIds: CourseId[] | null;
  seenBookingIds: BookingId[];
  cancelReason: string | null;
}

export const SHORTEN_SCOPES = ['DAY', 'LATER'] as const satisfies readonly SessionScope[];

export type ShortenScope = (typeof SHORTEN_SCOPES)[number];

export interface ShortenRequest {
  scope: ShortenScope;
  startTime: string;
  endTime: string;
  seenBookingIds: BookingId[];
  cancelReason: string | null;
}

export type MoveWhere = { date: string } | { dayOfWeek: DayOfWeek };

export interface MoveRequest {
  scope: SessionScope;
  date: string | null;
  dayOfWeek: DayOfWeek | null;
  startTime: string;
  seenBookingIds: BookingId[];
}

export interface EndHoursRequest {
  seenBookingIds: BookingId[];
  cancelReason: string;
}

export interface BookingRequest {
  slotId: SlotId;
  taskId: TaskId | null;
  studentMsg: string | null;
}

export interface TutorFilters {
  keyword?: string;
  subjectId?: SubjectId;
  courseNumber?: string;
}

export interface ReportRange {
  from: string;
  to: string;
}

export interface LogHoursRequest {
  minutes: number;
  presentBookingIds: BookingId[];
  walkIns: number;
}

export interface CourseRequest {
  subjectId: SubjectId;
  number: string;
}
