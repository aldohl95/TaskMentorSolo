import { api } from '../api/client.ts';
import {
  OwnStudentProfileResponseSchema,
  StudentProfileResponseSchema,
  type StudentId,
  type StudentProfileRequest
} from '../api/schemas.ts';

const studentService = {
  createOrUpdateProfile: (profile: StudentProfileRequest) =>
    api.put('/students/profile', profile, OwnStudentProfileResponseSchema),
  getMyProfile: () => api.get('/students/profile', OwnStudentProfileResponseSchema),
  getStudentProfile: (studentId: StudentId) => api.get(`/students/${studentId}/profile`, StudentProfileResponseSchema)
};

export default studentService;
