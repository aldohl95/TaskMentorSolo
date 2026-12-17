import { z } from 'zod';
import { api } from '../api/client.ts';
import {
  TaskResponseSchema,
  type Category,
  type MentorId,
  type TaskId,
  type TaskRequest
} from '../api/schemas.ts';

const taskService = {
  createTask: (task: TaskRequest) => api.post('/tasks', task, TaskResponseSchema),
  updateTask: (taskId: TaskId, task: TaskRequest) => api.put(`/tasks/${taskId}`, task, TaskResponseSchema),
  deleteTask: (taskId: TaskId) => api.delete(`/tasks/${taskId}`),
  getTask: (taskId: TaskId) => api.get(`/tasks/${taskId}`, TaskResponseSchema),
  getTasksByMentor: (mentorId: MentorId) => api.get(`/tasks/mentor/${mentorId}`, z.array(TaskResponseSchema)),
  getTasksByCategory: (category: Category) => api.get(`/tasks/category/${category}`, z.array(TaskResponseSchema))
};

export default taskService;
