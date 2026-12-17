export const PROFILE_STATUS = { LOADING: 'loading', READY: 'ready', FAILED: 'failed' } as const;

export type ProfileStatus = (typeof PROFILE_STATUS)[keyof typeof PROFILE_STATUS];

export const statusAfterLoadError = (error: unknown): ProfileStatus =>
  (error as { response?: { status?: number } } | null)?.response?.status === 404
    ? PROFILE_STATUS.READY
    : PROFILE_STATUS.FAILED;
