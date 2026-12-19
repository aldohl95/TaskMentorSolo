export type Notice = { kind: 'success' | 'error'; text: string } | null;
export type Notify = (notice: Notice) => void;
