import { api } from '../api/client.ts';
import {
  StudentProfileResponseSchema,
  type StudentId,
  type StudentProfileRequest
} from '../api/schemas.ts';

const studentService = {
  createOrUpdateProfile: (profile: StudentProfileRequest) =>
    api.put('/students/profile', profile, StudentProfileResponseSchema),
  getMyProfile: () => api.get('/students/profile', StudentProfileResponseSchema),
  getStudentProfile: (studentId: StudentId) => api.get(`/students/${studentId}/profile`, StudentProfileResponseSchema)
};

export default studentService;
