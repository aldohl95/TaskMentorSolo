import axios from 'axios';
import authHeader from '../utils/authHeader';
import type { AvailabilityRuleRequest, AvailabilityRuleResponse, SlotResponse } from '../types/api.ts';

const API_URL = 'http://localhost:8080/api/availability';

const publish = async (rule: AvailabilityRuleRequest) => {
  const response = await axios.post<AvailabilityRuleResponse>(API_URL, rule, {
    headers: authHeader()
  });
  return response.data;
};

const getMyUpcomingSlots = async () => {
  const response = await axios.get<SlotResponse[]>(`${API_URL}/slots`, {
    headers: authHeader()
  });
  return response.data;
};

const cancelSession = async (slotId: number, reason: string) => {
  const response = await axios.post<SlotResponse>(`${API_URL}/slots/${slotId}/cancel`, { reason }, {
    headers: authHeader()
  });
  return response.data;
};

const availabilityService = {
  publish,
  getMyUpcomingSlots,
  cancelSession
};

export default availabilityService;
