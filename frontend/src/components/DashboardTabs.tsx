import { Activity, type ReactNode } from 'react';
import type { Notice } from '../utils/notice';
import CrashCatcher from './CrashCatcher';
import NoticeBanner from './NoticeBanner';

interface Tab<Id extends string> {
  id: Id;
  label: string;
  content: ReactNode;
}

interface DashboardTabsProps<Id extends string> {
  side: 'student' | 'mentor' | 'admin';
  tabs: Tab<Id>[];
  active: Id;
  notice: Notice;
  onChange: (id: Id) => void;
}

function DashboardTabs<Id extends string>({ side, tabs, active, notice, onChange }: DashboardTabsProps<Id>) {
  return (
    <div>
      <div className="border-b border-gray-200 mb-6">
        <nav className="-mb-px flex space-x-8 overflow-x-auto">
          {tabs.map(({ id, label }) => (
            <button
              key={id}
              onClick={() => onChange(id)}
              className={`${
                active === id
                  ? 'border-indigo-500 text-indigo-600'
                  : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
              } whitespace-nowrap py-4 px-1 border-b-2 font-medium text-sm`}
            >
              {label}
            </button>
          ))}
        </nav>
      </div>

      <NoticeBanner notice={notice} />

      {tabs.map(({ id, content }) => (
        <Activity key={id} mode={active === id ? 'visible' : 'hidden'}>
          <CrashCatcher tab={`${side}/${id}`}>{content}</CrashCatcher>
        </Activity>
      ))}
    </div>
  );
}

export default DashboardTabs;
