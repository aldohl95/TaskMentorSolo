import useAuth from '../auth/useAuth';
import { LINK } from '../utils/styles';
import LogoutButton from './LogoutButton';

function SignedInAs() {
  const { user } = useAuth();
  return (
    <>
      <p className="xl:hidden text-mauve">Signed in as {user?.email}</p>
      <div className="lg:hidden">
        <LogoutButton label="Log out of this device" className={LINK} />
      </div>
    </>
  );
}

export default SignedInAs;
