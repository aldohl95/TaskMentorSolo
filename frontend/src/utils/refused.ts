import { isAxiosError } from 'axios';

export const isRefused = (error: unknown) =>
  isAxiosError(error) && (error.response?.status === 400 || error.response?.status === 409);
