import { isAxiosError } from 'axios';

export const isRefusedLink = (error: unknown) =>
  isAxiosError(error) &&
  error.response?.status === 400 &&
  (!error.response.data?.errors || 'token' in error.response.data.errors);

export const isConflict = (error: unknown) => isAxiosError(error) && error.response?.status === 409;

export const isRefused = (error: unknown) =>
  isAxiosError(error) && (error.response?.status === 400 || error.response?.status === 409);
