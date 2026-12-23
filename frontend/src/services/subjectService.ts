import { z } from 'zod';
import { api } from '../api/client.ts';
import { SubjectResponseSchema, TutoredSubjectResponseSchema, type SubjectId } from '../api/schemas.ts';

const subjectService = {
  listOpen: () => api.get('/subjects', z.array(SubjectResponseSchema)),
  listTutored: () => api.get('/subjects/tutored', z.array(TutoredSubjectResponseSchema), { needsLogin: false }),
  listAll: () => api.get('/admin/subjects', z.array(SubjectResponseSchema)),
  create: (name: string) => api.post('/admin/subjects', { name }, SubjectResponseSchema),
  rename: (subjectId: SubjectId, name: string) =>
    api.put(`/admin/subjects/${subjectId}/name`, { name }, SubjectResponseSchema),
  setRetired: (subjectId: SubjectId, retired: boolean) =>
    api.put(`/admin/subjects/${subjectId}/retired`, { retired }, SubjectResponseSchema)
};

export default subjectService;
