import { queryOptions } from '@tanstack/react-query';
import { isAxiosError } from 'axios';
import allowedEmailService from '../services/allowedEmailService';
import adminMentorService from '../services/adminMentorService';
import authService from '../services/authService';
import availabilityService from '../services/availabilityService';
import bookingService from '../services/bookingService';
import helpService from '../services/helpService';
import mentorService from '../services/mentorService';
import studentService from '../services/studentService';
import subjectService from '../services/subjectService';
import courseService from '../services/courseService';
import hoursService from '../services/hoursService';
import reportService from '../services/reportService';
import type {
  ApprovalStatus,
  CourseId,
  MentorId,
  MentorProfileResponse,
  MoveWhere,
  ReportRange,
  SessionScope,
  ShortenScope,
  SlotId,
  TutorFilters,
  UserId
} from './schemas.ts';

const nullIfNotFound = async <T>(load: Promise<T>): Promise<T | null> => {
  try {
    return await load;
  } catch (error) {
    if (isAxiosError(error) && error.response?.status === 404) return null;
    throw error;
  }
};

export const KEYS = {
  emailVerified: ['emailVerified'],
  studentProfile: ['studentProfile'],
  mentorProfile: ['mentorProfile'],
  mentorToBook: ['mentorToBook'],
  bookings: ['bookings'],
  slots: ['slots'],
  sessionChanges: ['sessionChanges'],
  adminMentors: ['adminMentors'],
  allowedEmails: ['allowedEmails'],
  help: ['help'],
  subjects: ['subjects'],
  tutored: ['tutored'],
  courses: ['courses'],
  adminCourses: ['adminCourses'],
  hours: ['hours'],
  attendance: ['attendance'],
  toSettle: ['toSettle'],
  reports: ['reports']
} as const;

export const emailVerifiedQuery = (userId: UserId) =>
  queryOptions({ queryKey: [...KEYS.emailVerified, userId], queryFn: authService.isEmailVerified });

export const studentProfileQuery = queryOptions({
  queryKey: KEYS.studentProfile,
  queryFn: () => nullIfNotFound(studentService.getMyProfile())
});

export const mentorProfileQuery = queryOptions({
  queryKey: KEYS.mentorProfile,
  queryFn: () => nullIfNotFound(mentorService.getMyProfile())
});

export const tutorDirectoryQuery = (filters: TutorFilters, size: number) =>
  queryOptions({
    queryKey: [...KEYS.slots, 'directory', filters, size],
    queryFn: () => mentorService.findTutors(filters, size)
  });

export const mentorToBookQuery = (mentor: MentorProfileResponse) =>
  queryOptions({
    queryKey: [...KEYS.mentorToBook, mentor.mentorId],
    queryFn: () => nullIfNotFound(mentorService.getMentorProfile(mentor.mentorId)),
    initialData: mentor
  });

export const tutoredSubjectsQuery = queryOptions({
  queryKey: KEYS.tutored,
  queryFn: subjectService.listTutored
});

export const openSubjectsQuery = queryOptions({
  queryKey: [...KEYS.subjects, 'open'],
  queryFn: subjectService.listOpen
});

export const allSubjectsQuery = queryOptions({
  queryKey: [...KEYS.subjects, 'all'],
  queryFn: subjectService.listAll
});

export const myCoursesQuery = queryOptions({
  queryKey: KEYS.courses,
  queryFn: courseService.listMine
});

export const courseRequestsQuery = queryOptions({
  queryKey: KEYS.adminCourses,
  queryFn: courseService.listRequests
});

export const helpQuery = queryOptions({
  queryKey: KEYS.help,
  queryFn: helpService.get
});

export const allowedEmailsQuery = queryOptions({
  queryKey: KEYS.allowedEmails,
  queryFn: allowedEmailService.list
});

export const studentBookingsQuery = queryOptions({
  queryKey: [...KEYS.bookings, 'student'],
  queryFn: bookingService.getMyBookingsAsStudent
});

export const mentorBookingsQuery = queryOptions({
  queryKey: [...KEYS.bookings, 'mentor'],
  queryFn: bookingService.getMyBookingsAsMentor
});

export const mySlotsQuery = queryOptions({
  queryKey: [...KEYS.slots, 'mine'],
  queryFn: availabilityService.getMyUpcomingSlots
});

export const uncoveredBookingsQuery = (slotId: SlotId, scope: SessionScope, courseIds: CourseId[]) =>
  queryOptions({
    queryKey: [...KEYS.slots, 'uncovered', slotId, scope, courseIds],
    queryFn: () => availabilityService.findUncovered(slotId, scope, courseIds)
  });

export const shortenPreviewQuery = (slotId: SlotId, scope: ShortenScope, startTime: string, endTime: string) =>
  queryOptions({
    queryKey: [...KEYS.sessionChanges, 'shorten', slotId, scope, startTime, endTime],
    queryFn: () => availabilityService.previewShorten(slotId, scope, startTime, endTime)
  });

export const movePreviewQuery = (
  slotId: SlotId,
  scope: SessionScope,
  where: MoveWhere,
  startTime: string
) =>
  queryOptions({
    queryKey: [...KEYS.sessionChanges, 'move', slotId, scope, where, startTime],
    queryFn: () => availabilityService.previewMove(slotId, scope, where, startTime)
  });

export const endHoursPreviewQuery = (slotId: SlotId) =>
  queryOptions({
    queryKey: [...KEYS.sessionChanges, 'end-hours', slotId],
    queryFn: () => availabilityService.previewEndHours(slotId)
  });

export const openTimesQuery = (mentorId: MentorId) =>
  queryOptions({
    queryKey: [...KEYS.slots, 'open', mentorId],
    queryFn: async () => (await nullIfNotFound(bookingService.getBookableSlots(mentorId))) ?? []
  });

export const dropInsQuery = (mentorId: MentorId) =>
  queryOptions({
    queryKey: [...KEYS.slots, 'drop-ins', mentorId],
    queryFn: async () => (await nullIfNotFound(bookingService.getDropIns(mentorId))) ?? { dropIns: [], more: false }
  });

export const adminMentorsQuery = (status: ApprovalStatus) =>
  queryOptions({
    queryKey: [...KEYS.adminMentors, status],
    queryFn: () => adminMentorService.list(status)
  });

export const loggableHoursQuery = queryOptions({
  queryKey: KEYS.hours,
  queryFn: hoursService.listLoggable
});

export const myAttendanceQuery = queryOptions({
  queryKey: KEYS.attendance,
  queryFn: hoursService.listMine
});

export const toSettleQuery = queryOptions({
  queryKey: KEYS.toSettle,
  queryFn: hoursService.listToSettle
});

export const myHoursReportQuery = (range: ReportRange | null) =>
  queryOptions({
    queryKey: [...KEYS.reports, 'mine', range],
    queryFn: () => reportService.mine(range)
  });

export const allHoursReportQuery = (range: ReportRange | null, mentorId: MentorId | null) =>
  queryOptions({
    queryKey: [...KEYS.reports, 'all', range, mentorId],
    queryFn: () => reportService.all(range, mentorId)
  });
