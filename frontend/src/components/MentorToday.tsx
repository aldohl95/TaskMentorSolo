import { Link } from 'react-router-dom';
import { MAIN_BUTTON, PAGE_TITLE } from '../utils/styles';

function MentorToday() {
  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>Welcome back</h1>
      <Link to="/mentor/schedule" className={MAIN_BUTTON}>Open your schedule</Link>
    </div>
  );
}

export default MentorToday;
