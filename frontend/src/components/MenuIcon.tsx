import type { Icon } from '../utils/addresses';

const PATHS: Record<Icon, string> = {
  home: 'M3 11 12 4l9 7v9h-6v-6H9v6H3z',
  search: 'M10.5 4a6.5 6.5 0 1 0 0 13 6.5 6.5 0 0 0 0-13zM15.5 15.5 21 21',
  calendar: 'M4 6h16v14H4zM4 10h16M8 3v5M16 3v5',
  clock: 'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18zM12 7v5l3 2',
  book: 'M4 5h7v15H4zM13 5h7v15h-7z',
  list: 'M4 6h16M4 12h16M4 18h10',
  people: 'M9 5a3.5 3.5 0 1 0 0 7 3.5 3.5 0 0 0 0-7zM2.5 20c.6-4 3-6 6.5-6s5.9 2 6.5 6M16 5.5a3 3 0 0 1 0 6M18 14.5c2 .7 3.2 2.5 3.5 5.5',
  chart: 'M4 20V10h4v10zM10 20V4h4v16zM16 20v-7h4v7z',
  person: 'M12 4a4 4 0 1 0 0 8 4 4 0 0 0 0-8zM4 21c1-5 4-7 8-7s7 2 8 7'
};

function MenuIcon({ icon }: { icon: Icon }) {
  return (
    <svg
      aria-hidden="true"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2"
      strokeLinejoin="round"
      strokeLinecap="round"
      className="size-6 lg:hidden"
    >
      <path d={PATHS[icon]} />
    </svg>
  );
}

export default MenuIcon;
