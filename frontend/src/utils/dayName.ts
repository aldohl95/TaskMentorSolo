import type { DayOfWeek } from '../api/schemas.ts';

export const dayName = (day: DayOfWeek) => day.charAt(0) + day.slice(1).toLowerCase();
