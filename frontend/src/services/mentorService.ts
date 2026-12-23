import { api } from '../api/client.ts';
import {
  MentorProfileResponseSchema,
  OwnMentorProfileResponseSchema,
  TutorDirectoryResponseSchema,
  type MentorId,
  type MentorProfileRequest,
  type TutorFilters
} from '../api/schemas.ts';

const mentorService = {
  createOrUpdateProfile: (profile: MentorProfileRequest) =>
    api.put('/mentors/profile', profile, OwnMentorProfileResponseSchema),
  getMyProfile: () => api.get('/mentors/profile', OwnMentorProfileResponseSchema),
  getMentorProfile: (mentorId: MentorId) =>
    api.get(`/mentors/${mentorId}/profile`, MentorProfileResponseSchema, { needsLogin: false }),
  findTutors: (filters: TutorFilters, size: number) =>
    api.get('/mentors/directory', TutorDirectoryResponseSchema, { params: { ...filters, size } })
};

export default mentorService;
