import axios from 'axios';
import authHeader from '../utils/authHeader';

const API_URL = 'http://localhost:8080/api/availability';

const publish = async (rule) => {
  const response = await axios.post(API_URL, rule, {
    headers: authHeader()
  });
  return response.data;
};

const getMyUpcomingSlots = async () => {
  const response = await axios.get(`${API_URL}/slots`, {
    headers: authHeader()
  });
  return response.data;
};

const availabilityService = {
  publish,
  getMyUpcomingSlots
};

export default availabilityService;
