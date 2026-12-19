import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  AvailabilityRuleResponseSchema,
  SessionTopicsResponseSchema,
  SlotResponseSchema,
  UncoveredBookingsResponseSchema,
  type AvailabilityRuleRequest,
  type CourseId,
  type SessionScope,
  type SessionTopicsRequest,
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
    api.put(`/availability/slots/${slotId}/topics`, request, SessionTopicsResponseSchema)
};

export default availabilityService;
