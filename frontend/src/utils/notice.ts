export type Notice = { kind: 'success' | 'error'; text: string } | null;
export type Notify = (notice: Notice, onPage?: string) => void;

export const SESSION_BOOKED: Notice = { kind: 'success', text: "Session booked! We've emailed you the details." };
