import type { Role } from '../api/schemas.ts';

export type Icon = 'home' | 'search' | 'calendar' | 'clock' | 'book' | 'list' | 'people' | 'chart' | 'person';

interface MenuItem {
  to: string;
  label: string;
  short?: string;
  icon: Icon;
}

export const MENU: Record<Role, MenuItem[]> = {
  STUDENT: [
    { to: '/home', label: 'Home', icon: 'home' },
    { to: '/find', label: 'Find a tutor', short: 'Find', icon: 'search' },
    { to: '/bookings', label: 'My bookings', short: 'Bookings', icon: 'calendar' }
  ],
  MENTOR: [
    { to: '/mentor/today', label: 'Today', icon: 'clock' },
    { to: '/mentor/schedule', label: 'Schedule', icon: 'calendar' },
    { to: '/mentor/courses', label: 'Courses and topics', short: 'Courses', icon: 'book' },
    { to: '/mentor/hours', label: 'Hours', icon: 'list' }
  ],
  ADMIN: [
    { to: '/admin/mentors', label: 'Mentors', icon: 'people' },
    { to: '/admin/courses', label: 'Courses', icon: 'book' },
    { to: '/admin/hours', label: 'Hours', icon: 'clock' },
    { to: '/admin/reports', label: 'Reports', icon: 'chart' },
    { to: '/admin/students', label: 'Students', icon: 'person' }
  ]
};

export const SIDES = [
  { role: 'STUDENT', label: 'Student' },
  { role: 'MENTOR', label: 'Mentor' }
] as const;

export const START: Record<Role, string> = { STUDENT: '/home', MENTOR: '/mentor/today', ADMIN: '/admin/mentors' };

export const PROFILE: Partial<Record<Role, string>> = { STUDENT: '/profile', MENTOR: '/mentor/profile' };

const ROLES: Role[] = ['STUDENT', 'MENTOR', 'ADMIN'];

export const roleOf = (address: string): Role | undefined =>
  ROLES.find((role) => PROFILE[role] === address || MENU[role].some(({ to }) => to === address));
