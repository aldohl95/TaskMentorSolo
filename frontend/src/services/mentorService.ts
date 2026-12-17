import axios from 'axios';
import authHeader from '../utils/authHeader';
import type { MentorProfileRequest, MentorProfileResponse, MentorSearchParams } from '../types/api.ts';

const API_URL = 'http://localhost:8080/api/mentors';

const createOrUpdateProfile = async (profileData: MentorProfileRequest) => {
  const response = await axios.put<MentorProfileResponse>(`${API_URL}/profile`, profileData, {
    headers: authHeader()
  });
  return response.data;
};

const getMyProfile = async () => {
  const response = await axios.get<MentorProfileResponse>(`${API_URL}/profile`, {
    headers: authHeader()
  });
  return response.data;
};

const getMentorProfile = async (mentorId: number) => {
  const response = await axios.get<MentorProfileResponse>(`${API_URL}/${mentorId}/profile`);
  return response.data;
};

const searchMentors = async (params: MentorSearchParams = {}) => {
  const response = await axios.get<MentorProfileResponse[]>(`${API_URL}/search`, {
    params
  });
  return response.data;
};

const mentorService = {
  createOrUpdateProfile,
  getMyProfile,
  getMentorProfile,
  searchMentors
};

export default mentorService;