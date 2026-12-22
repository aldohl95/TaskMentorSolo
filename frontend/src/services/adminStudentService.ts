import { api } from '../api/client.ts';
import { AdminStudentResponseSchema, type StudentId } from '../api/schemas.ts';

const adminStudentService = {
  find: (email: string) => api.post('/admin/students/search', { email }, AdminStudentResponseSchema),
  changeCollegeId: (studentId: StudentId, collegeId: string, reason: string) =>
    api.put(`/admin/students/${studentId}/college-id`, { collegeId, reason }, AdminStudentResponseSchema)
};

export default adminStudentService;
