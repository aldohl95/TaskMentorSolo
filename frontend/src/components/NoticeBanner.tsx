import type { Notice } from '../utils/notice';
import { BAD_NOTICE, GOOD_NOTICE } from '../utils/styles';

function NoticeBanner({ notice }: { notice: Notice }) {
  if (!notice) return null;
  return (
    <div role="status" className={`mb-5 ${notice.kind === 'success' ? GOOD_NOTICE : BAD_NOTICE}`}>
      {notice.text}
    </div>
  );
}

export default NoticeBanner;
