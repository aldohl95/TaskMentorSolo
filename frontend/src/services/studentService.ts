import axios from 'axios';
import authHeader from '../utils/authHeader';
import type { StudentProfileRequest, StudentProfileResponse } from '../types/api.ts';

const API_URL = 'http://localhost:8080/api/students';

const createOrUpdateProfile = async (profileData: StudentProfileRequest) => {
  const response = await axios.put<StudentProfileResponse>(`${API_URL}/profile`, profileData, {
    headers: authHeader()
  });
  return response.data;
};

const getMyProfile = async () => {
  const response = await axios.get<StudentProfileResponse>(`${API_URL}/profile`, {
    headers: authHeader()
  });
  return response.data;
};

const getStudentProfile = async (studentId: number) => {
  const response = await axios.get<StudentProfileResponse>(`${API_URL}/${studentId}/profile`, {
    headers: authHeader()
  });
  return response.data;
};

const studentService = {
  createOrUpdateProfile,
  getMyProfile,
  getStudentProfile
};

export default studentService;