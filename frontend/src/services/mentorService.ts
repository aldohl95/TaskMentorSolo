import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  MentorProfileResponseSchema,
  type MentorId,
  type MentorProfileRequest,
  type MentorSearchParams
} from '../api/schemas.ts';

const mentorService = {
  createOrUpdateProfile: (profile: MentorProfileRequest) =>
    api.put('/mentors/profile', profile, MentorProfileResponseSchema),
  getMyProfile: () => api.get('/mentors/profile', MentorProfileResponseSchema),
  getMentorProfile: (mentorId: MentorId) =>
    api.get(`/mentors/${mentorId}/profile`, MentorProfileResponseSchema, { signedIn: false }),
  searchMentors: (params: MentorSearchParams = {}) =>
    api.get('/mentors/search', z.array(MentorProfileResponseSchema), { params, signedIn: false })
};

export default mentorService;
