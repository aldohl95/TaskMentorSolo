export const PROFILE_STATUS = { LOADING: 'loading', READY: 'ready', FAILED: 'failed' };

export const statusAfterLoadError = (error) =>
  error?.response?.status === 404 ? PROFILE_STATUS.READY : PROFILE_STATUS.FAILED;
