import { api } from '../api/client.ts';
import { HelpResponseSchema } from '../api/schemas.ts';

const helpService = {
  get: () => api.get('/help', HelpResponseSchema, { needsLogin: false })
};

export default helpService;
