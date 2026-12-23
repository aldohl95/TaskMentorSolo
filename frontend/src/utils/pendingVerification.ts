const STORAGE_KEY = 'verificationToken';

export const rememberVerification = (token: string) => sessionStorage.setItem(STORAGE_KEY, token);

export const pendingVerification = () => sessionStorage.getItem(STORAGE_KEY);

export const forgetVerification = () => sessionStorage.removeItem(STORAGE_KEY);
