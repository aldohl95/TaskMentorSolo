import type { WeeklyHours } from '../api/schemas.ts';

export const toMinutes = (time: string) => {
  const [hours = 0, minutes = 0] = time.split(':').map(Number);
  return hours * 60 + minutes;
};

const fromMinutes = (total: number) =>
  `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;

export const sessionEdges = ({ from, to, sessionMinutes }: WeeklyHours) => {
  const edges: string[] = [];
  for (let minute = toMinutes(from); minute <= toMinutes(to); minute += sessionMinutes) {
    edges.push(fromMinutes(minute));
  }
  return edges;
};
