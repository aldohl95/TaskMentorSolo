import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  AvailabilityRuleResponseSchema,
  SlotResponseSchema,
  type AvailabilityRuleRequest,
  type SlotId
} from '../api/schemas.ts';

const availabilityService = {
  publish: (rule: AvailabilityRuleRequest) => api.post('/availability', rule, AvailabilityRuleResponseSchema),
  getMyUpcomingSlots: () => api.get('/availability/slots', z.array(SlotResponseSchema)),
  cancelSession: (slotId: SlotId, reason: string) =>
    api.post(`/availability/slots/${slotId}/cancel`, { reason }, SlotResponseSchema)
};

export default availabilityService;
