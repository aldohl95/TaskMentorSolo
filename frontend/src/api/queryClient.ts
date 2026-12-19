import { QueryClient } from '@tanstack/react-query';

export const createQueryClient = () =>
  new QueryClient({
    defaultOptions: {
      queries: { gcTime: Infinity, retry: false, networkMode: 'always' },
      mutations: { networkMode: 'always' }
    }
  });
