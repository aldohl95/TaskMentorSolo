import { Link } from 'react-router-dom';
import { LINK } from '../utils/styles';

function HelpLink() {
  return <Link to="/help" className={LINK}>Help and privacy</Link>;
}

export default HelpLink;
