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
  const [notice, setNotice] = useState<Arrival>(arrival);
  const [shown, setShown] = useState(pathname);

  if (shown !== pathname) {
    setShown(pathname);
    if (notice?.address !== pathname) setNotice(null);
  }

  useEffect(() => {
    if (cameFrom === 'PUSH') document.documentElement.scrollTop = 0;
  }, [pathname, cameFrom]);

  return (
    <>
      {notice?.address === pathname && <NoticeBanner notice={notice.notice} />}
      {pages.map(({ address, content }) => (
        <Activity key={address} mode={address === pathname ? 'visible' : 'hidden'}>
          <CrashCatcher page={address}>
            {content((next, onPage = address) => setNotice({ address: onPage, notice: next }))}
          </CrashCatcher>
        </Activity>
      ))}
    </>
  );
}

export default PageStack;
