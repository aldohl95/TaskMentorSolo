import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  AdminAttendanceResponseSchema,
  AdminSessionResponseSchema,
  HourLogResponseSchema,
  LoggableSessionResponseSchema,
  MyAttendanceResponseSchema,
  ToSettleResponseSchema,
  type AttendanceId,
  type HourLogId,
  type LogHoursRequest,
  type SlotId
} from '../api/schemas.ts';

const hoursService = {
  listLoggable: () => api.get('/availability/hours', z.array(LoggableSessionResponseSchema)),
  log: (slotId: SlotId, request: LogHoursRequest) =>
    api.post(`/availability/slots/${slotId}/hours`, request, HourLogResponseSchema),
  change: (slotId: SlotId, request: LogHoursRequest) =>
    api.put(`/availability/slots/${slotId}/hours`, request, HourLogResponseSchema),
  listMine: () => api.get('/attendance/mine', z.array(MyAttendanceResponseSchema)),
  confirm: (attendanceId: AttendanceId) =>
    api.post(`/attendance/${attendanceId}/confirm`, {}, MyAttendanceResponseSchema),
  dispute: (attendanceId: AttendanceId) =>
    api.post(`/attendance/${attendanceId}/dispute`, {}, MyAttendanceResponseSchema),
  listToSettle: () => api.get('/admin/attendance', ToSettleResponseSchema),
  confirmRow: (attendanceId: AttendanceId) =>
    api.post(`/admin/attendance/${attendanceId}/confirm`, {}, AdminAttendanceResponseSchema),
  rejectRow: (attendanceId: AttendanceId, reason: string) =>
    api.post(`/admin/attendance/${attendanceId}/reject`, { reason }, AdminAttendanceResponseSchema),
  confirmSession: (hourLogId: HourLogId) =>
    api.post(`/admin/hours/${hourLogId}/confirm`, {}, AdminSessionResponseSchema),
  rejectSession: (hourLogId: HourLogId, reason: string) =>
    api.post(`/admin/hours/${hourLogId}/reject`, { reason }, AdminSessionResponseSchema)
};

export default hoursService;
