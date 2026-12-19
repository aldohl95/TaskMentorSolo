import type { Notice } from '../utils/notice';

function NoticeBanner({ notice }: { notice: Notice }) {
  if (!notice) return null;
  return (
    <div
      role="status"
      className={`mb-4 p-4 rounded ${notice.kind === 'success' ? 'bg-green-50 text-green-800' : 'bg-red-50 text-red-800'}`}
    >
      {notice.text}
    </div>
  );
}

export default NoticeBanner;
