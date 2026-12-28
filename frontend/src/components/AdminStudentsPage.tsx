import type { Notify } from '../utils/notice';
import LetSomeoneJoin from './LetSomeoneJoin';
import { PAGE_TITLE } from '../utils/styles';

function AdminStudentsPage({ onNotice }: { onNotice: Notify }) {
  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>Students</h1>
      <LetSomeoneJoin onNotice={onNotice} />
    </div>
  );
}

export default AdminStudentsPage;
