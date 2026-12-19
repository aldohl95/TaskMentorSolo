import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  AdminCourseResponseSchema,
  CourseResponseSchema,
  DroppedCourseResponseSchema,
  OwnCourseResponseSchema,
  WithdrawnCourseResponseSchema,
  type CourseId,
  type CourseRequest
} from '../api/schemas.ts';

const courseService = {
  listMine: () => api.get('/mentors/courses', z.array(OwnCourseResponseSchema)),
  ask: (request: CourseRequest) => api.post('/mentors/courses', request, CourseResponseSchema),
  cancelRequest: (courseId: CourseId) => api.delete(`/mentors/courses/${courseId}`),
  drop: (courseId: CourseId, choice: { keepBookings: boolean; cancelReason: string | null }) =>
    api.post(`/mentors/courses/${courseId}/drop`, choice, DroppedCourseResponseSchema),
  listRequests: () => api.get('/admin/courses', z.array(AdminCourseResponseSchema)),
  approve: (courseId: CourseId) => api.post(`/admin/courses/${courseId}/approve`, {}, CourseResponseSchema),
  refuse: (courseId: CourseId, reason: string) =>
    api.post(`/admin/courses/${courseId}/refuse`, { reason }, CourseResponseSchema),
  withdraw: (courseId: CourseId, reason: string) =>
    api.post(`/admin/courses/${courseId}/withdraw`, { reason }, WithdrawnCourseResponseSchema)
};

export default courseService;
