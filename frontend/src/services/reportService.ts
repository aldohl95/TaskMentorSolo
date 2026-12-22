import { z } from 'zod';
import { api } from '../api/client.ts';
import { HoursReportResponseSchema, type MentorId, type ReportRange } from '../api/schemas.ts';

const paramsFor = (range: ReportRange | null, mentorId: MentorId | null = null) => ({
  ...range,
  ...(mentorId === null ? {} : { mentorId })
});

const reportService = {
  mine: (range: ReportRange | null) => api.get('/reports/hours', HoursReportResponseSchema, { params: paramsFor(range) }),
  mineCsv: (range: ReportRange | null) => api.get('/reports/hours.csv', z.string(), { params: paramsFor(range) }),
  all: (range: ReportRange | null, mentorId: MentorId | null) =>
    api.get('/admin/reports/hours', HoursReportResponseSchema, { params: paramsFor(range, mentorId) }),
  allCsv: (range: ReportRange | null, mentorId: MentorId | null) =>
    api.get('/admin/reports/hours.csv', z.string(), { params: paramsFor(range, mentorId) })
};

export default reportService;
