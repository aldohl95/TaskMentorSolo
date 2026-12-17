/**
 * Turns any axios error into a string that is safe to render.
 *
 * The API answers errors with RFC 9457 problem details:
 *   {status, detail: "Email already registered"}
 *   {status, detail: "Validation failed", errors: {email: "Invalid email format"}}
 * Field errors are preferred because they say what to fix. Rendering an object directly
 * crashes React, so everything is normalized to a string here.
 */
interface HttpErrorLike {
  request?: unknown;
  response?: { data?: unknown };
}

export default function getErrorMessage(err: unknown, fallback = 'Something went wrong. Please try again.'): string {
  const error = (typeof err === 'object' && err !== null ? err : {}) as HttpErrorLike;
  if (!error.response) {
    return error.request ? 'Cannot reach the server. Is the backend running?' : fallback;
  }
  const data = error.response.data;
  if (typeof data === 'string' && data.trim()) return data;
  if (data && typeof data === 'object') {
    const body = data as Record<string, unknown>;
    if (body.errors && typeof body.errors === 'object') {
      const fieldMessages = Object.values(body.errors).filter((v): v is string => typeof v === 'string');
      if (fieldMessages.length) return fieldMessages.join(' ');
    }
    if (typeof body.detail === 'string') return body.detail;
    if (typeof body.error === 'string') return body.error;
    if (typeof body.message === 'string') return body.message;
  }
  return fallback;
}
