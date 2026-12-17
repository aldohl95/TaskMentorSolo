import axios from 'axios';
import authHeader from '../utils/authHeader';
import type { Category, TaskRequest, TaskResponse } from '../types/api.ts';

const API_URL = 'http://localhost:8080/api/tasks';

const createTask = async (taskData: TaskRequest) => {
  const response = await axios.post<TaskResponse>(API_URL, taskData, {
    headers: authHeader()
  });
  return response.data;
};

const updateTask = async (taskId: number, taskData: TaskRequest) => {
  const response = await axios.put<TaskResponse>(`${API_URL}/${taskId}`, taskData, {
    headers: authHeader()
  });
  return response.data;
};

const deleteTask = async (taskId: number) => {
  const response = await axios.delete(`${API_URL}/${taskId}`, {
    headers: authHeader()
  });
  return response.data;
};

const getTask = async (taskId: number) => {
  const response = await axios.get<TaskResponse>(`${API_URL}/${taskId}`, {
    headers: authHeader()
  });
  return response.data;
};

const getTasksByMentor = async (mentorId: number) => {
  const response = await axios.get<TaskResponse[]>(`${API_URL}/mentor/${mentorId}`, {
    headers: authHeader()
  });
  return response.data;
};

const getTasksByCategory = async (category: Category) => {
  const response = await axios.get<TaskResponse[]>(`${API_URL}/category/${category}`, {
    headers: authHeader()
  });
  return response.data;
};

const taskService = {
  createTask,
  updateTask,
  deleteTask,
  getTask,
  getTasksByMentor,
  getTasksByCategory
};

export default taskService;