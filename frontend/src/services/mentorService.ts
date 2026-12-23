import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  MentorProfileResponseSchema,
  OwnMentorProfileResponseSchema,
  type MentorId,
  type MentorProfileRequest,
  type MentorSearchParams
} from '../api/schemas.ts';

const mentorService = {
  createOrUpdateProfile: (profile: MentorProfileRequest) =>
    api.put('/mentors/profile', profile, OwnMentorProfileResponseSchema),
  getMyProfile: () => api.get('/mentors/profile', OwnMentorProfileResponseSchema),
  getMentorProfile: (mentorId: MentorId) =>
    api.get(`/mentors/${mentorId}/profile`, MentorProfileResponseSchema, { needsLogin: false }),
  searchMentors: (params: MentorSearchParams = {}) =>
    api.get('/mentors/search', z.array(MentorProfileResponseSchema), { params, needsLogin: false })
};

export default mentorService;
