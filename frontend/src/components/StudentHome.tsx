import { Link } from 'react-router-dom';
import { MAIN_BUTTON, PAGE_TITLE } from '../utils/styles';

function StudentHome() {
  return (
    <div className="space-y-6">
      <h1 className={PAGE_TITLE}>Welcome back</h1>
      <Link to="/find" className={MAIN_BUTTON}>Find a tutor</Link>
    </div>
  );
}

export default StudentHome;
