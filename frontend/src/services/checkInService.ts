import { api } from '../api/client.ts';
import { CheckInResponseSchema } from '../api/schemas.ts';

const checkInService = {
  checkIn: (code: string) => api.post('/check-ins', { code }, CheckInResponseSchema)
};

export default checkInService;
