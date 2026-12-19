import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  AdminMentorResponseSchema,
  RemovedMentorResponseSchema,
  type ApprovalStatus,
  type MentorId,
  type Standing
} from '../api/schemas.ts';

const adminMentorService = {
  list: (status: ApprovalStatus) =>
    api.get('/admin/mentors', z.array(AdminMentorResponseSchema), { params: { status } }),
  approve: (mentorId: MentorId, standing: Standing) =>
    api.post(`/admin/mentors/${mentorId}/approve`, { standing }, AdminMentorResponseSchema),
  refuse: (mentorId: MentorId, reason: string) =>
    api.post(`/admin/mentors/${mentorId}/refuse`, { reason }, AdminMentorResponseSchema),
  remove: (mentorId: MentorId, reason: string) =>
    api.post(`/admin/mentors/${mentorId}/remove`, { reason }, RemovedMentorResponseSchema),
  restore: (mentorId: MentorId) =>
    api.post(`/admin/mentors/${mentorId}/restore`, {}, AdminMentorResponseSchema),
  changeStanding: (mentorId: MentorId, standing: Standing) =>
    api.put(`/admin/mentors/${mentorId}/standing`, { standing }, AdminMentorResponseSchema)
};

export default adminMentorService;
