import { z } from 'zod';
import { RoleSchema, UserIdSchema, type Role, type UserId } from './schemas.ts';

const STORAGE_KEY = 'side';

const SavedSideSchema = z.object({ userId: UserIdSchema, side: RoleSchema });

export const readSide = (userId: UserId): Role | null => {
  try {
    const saved = SavedSideSchema.safeParse(JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null'));
    return saved.success && saved.data.userId === userId ? saved.data.side : null;
  } catch {
    return null;
  }
};

export const saveSide = (userId: UserId, side: Role) => {
  localStorage.setItem(STORAGE_KEY, JSON.stringify({ userId, side }));
};
