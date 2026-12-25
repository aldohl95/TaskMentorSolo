import { z } from 'zod';
import { api } from '../api/client.ts';
import { AllowedEmailResponseSchema, type AllowedEmailId } from '../api/schemas.ts';

const allowedEmailService = {
  list: () => api.get('/admin/allowed-emails', z.array(AllowedEmailResponseSchema)),
  add: (email: string) => api.post('/admin/allowed-emails', { email }, AllowedEmailResponseSchema),
  remove: (allowedEmailId: AllowedEmailId) => api.delete(`/admin/allowed-emails/${allowedEmailId}`)
};

export default allowedEmailService;
