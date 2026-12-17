/**
 * Turns any axios error into a string that is safe to render.
 *
 * The API answers errors with RFC 9457 problem details:
 *   {status, detail: "Email already registered"}
 *   {status, detail: "Validation failed", errors: {email: "Invalid email format"}}
 * Field errors are preferred because they say what to fix. Rendering an object directly
 * crashes React, so everything is normalized to a string here.
 */
export default function getErrorMessage(err: unknown, fallback = 'Something went wrong. Please try again.'): string {
  if (typeof err !== 'object' || err === null) return fallback;
  if (!('response' in err) || !err.response) {
    return 'request' in err && err.request ? 'Cannot reach the server. Is the backend running?' : fallback;
  }
  const { response } = err;
  const data = typeof response === 'object' && 'data' in response ? response.data : undefined;
  if (typeof data === 'string' && data.trim()) return data;
  if (typeof data === 'object' && data !== null) {
    if ('errors' in data && typeof data.errors === 'object' && data.errors !== null) {
      const fieldMessages = Object.values(data.errors).filter((v): v is string => typeof v === 'string');
      if (fieldMessages.length) return fieldMessages.join(' ');
    }
    if ('detail' in data && typeof data.detail === 'string') return data.detail;
    if ('error' in data && typeof data.error === 'string') return data.error;
    if ('message' in data && typeof data.message === 'string') return data.message;
  }
  return fallback;
}
