import { Activity, useEffect, useState, type ReactNode } from 'react';
import { useLocation, useNavigationType } from 'react-router-dom';
import type { Notice, Notify } from '../utils/notice';
import CrashCatcher from './CrashCatcher';
import NoticeBanner from './NoticeBanner';

interface Page {
  address: string;
  content: (onNotice: Notify) => ReactNode;
}

export type Arrival = { address: string; notice: Notice } | null;

interface PageStackProps {
  pages: Page[];
  arrival?: Arrival;
}

function PageStack({ pages, arrival = null }: PageStackProps) {
  const { pathname } = useLocation();
  const cameFrom = useNavigationType();
  const [notices, setNotices] = useState<Record<string, Notice>>(arrival ? { [arrival.address]: arrival.notice } : {});
  const [shown, setShown] = useState(pathname);

  const say = (address: string, notice: Notice) => setNotices((current) => ({ ...current, [address]: notice }));

  if (shown !== pathname) {
    setShown(pathname);
    say(shown, null);
  }

  useEffect(() => {
    if (cameFrom === 'PUSH') document.documentElement.scrollTop = 0;
  }, [pathname, cameFrom]);

  return (
    <>
      <NoticeBanner notice={notices[pathname] ?? null} />
      {pages.map(({ address, content }) => (
        <Activity key={address} mode={address === pathname ? 'visible' : 'hidden'}>
          <CrashCatcher page={address}>
            {content((notice, onPage = address) => say(onPage, notice))}
          </CrashCatcher>
        </Activity>
      ))}
    </>
  );
}

export default PageStack;
