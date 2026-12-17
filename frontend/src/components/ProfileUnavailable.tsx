import { PROFILE_STATUS, type ProfileStatus } from '../utils/profileStatus';

function ProfileUnavailable({ status, onRetry }: { status: ProfileStatus; onRetry: () => void }) {
  return (
    <div className="bg-white shadow rounded-lg p-6">
      {status === PROFILE_STATUS.LOADING ? (
        <p className="text-gray-600">Loading...</p>
      ) : (
        <div role="alert">
          <p className="text-red-800 mb-4">We couldn&apos;t load your profile. Nothing has been changed.</p>
          <button
            type="button"
            onClick={onRetry}
            className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700"
          >
            Try again
          </button>
        </div>
      )}
    </div>
  );
}

export default ProfileUnavailable;
