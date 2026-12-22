const STORAGE_KEY = 'checkInCode';

export const rememberCheckInCode = (code: string) => sessionStorage.setItem(STORAGE_KEY, code);

export const pendingCheckInCode = () => sessionStorage.getItem(STORAGE_KEY);

export const forgetCheckInCode = () => sessionStorage.removeItem(STORAGE_KEY);
