import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  AvailabilityRuleResponseSchema,
  MovePreviewSchema,
  MoveResponseSchema,
  SessionChangePreviewSchema,
  SessionChangeResponseSchema,
  SessionTopicsResponseSchema,
  SlotResponseSchema,
  UncoveredBookingsResponseSchema,
  type AvailabilityRuleRequest,
  type CourseId,
  type EndHoursRequest,
  type MoveRequest,
  type MoveWhere,
  type SessionScope,
  type SessionTopicsRequest,
  type ShortenRequest,
  type ShortenScope,
  type SlotId
} from '../api/schemas.ts';

const availabilityService = {
  publish: (rule: AvailabilityRuleRequest) => api.post('/availability', rule, AvailabilityRuleResponseSchema),
  getMyUpcomingSlots: () => api.get('/availability/slots', z.array(SlotResponseSchema)),
  cancelSession: (slotId: SlotId, reason: string) =>
    api.post(`/availability/slots/${slotId}/cancel`, { reason }, SlotResponseSchema),
  findUncovered: (slotId: SlotId, scope: SessionScope, courseIds: CourseId[]) =>
    api.get(`/availability/slots/${slotId}/topics/uncovered`, UncoveredBookingsResponseSchema, {
      params: { scope, courseIds: courseIds.join(',') }
    }),
  changeTopics: (slotId: SlotId, request: SessionTopicsRequest) =>
    api.put(`/availability/slots/${slotId}/topics`, request, SessionTopicsResponseSchema),
  previewShorten: (slotId: SlotId, scope: ShortenScope, startTime: string, endTime: string) =>
    api.get(`/availability/slots/${slotId}/shorten`, SessionChangePreviewSchema, {
      params: { scope, startTime, endTime }
    }),
  shorten: (slotId: SlotId, request: ShortenRequest) =>
    api.post(`/availability/slots/${slotId}/shorten`, request, SessionChangeResponseSchema),
  previewEndHours: (slotId: SlotId) => api.get(`/availability/slots/${slotId}/end-hours`, SessionChangePreviewSchema),
  endHours: (slotId: SlotId, request: EndHoursRequest) =>
    api.post(`/availability/slots/${slotId}/end-hours`, request, SessionChangeResponseSchema),
  previewMove: (slotId: SlotId, scope: SessionScope, where: MoveWhere, startTime: string) =>
    api.get(`/availability/slots/${slotId}/move`, MovePreviewSchema, { params: { scope, ...where, startTime } }),
  move: (slotId: SlotId, request: MoveRequest) => api.post(`/availability/slots/${slotId}/move`, request, MoveResponseSchema)
};

export default availabilityService;
