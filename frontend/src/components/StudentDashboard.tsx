import { useState, useEffect, type FormEvent } from 'react';
import studentService from '../services/studentService';
import mentorService from '../services/mentorService';
import bookingService from '../services/bookingService';
import getErrorMessage from '../utils/errorMessage';
import type { Notice } from '../utils/notice';
import { bookingState, canStillCancel, upcomingFirst } from '../utils/bookings';
import { PROFILE_STATUS, statusAfterLoadError, type ProfileStatus } from '../utils/profileStatus';
import type { BookingId, BookingResponse, MentorProfileResponse, StudentProfileRequest } from '../api/schemas.ts';
import BookingCard from './BookingCard';
import BookSessionDialog from './BookSessionDialog';
import ProfileUnavailable from './ProfileUnavailable';

function StudentDashboard() {
  const [activeTab, setActiveTab] = useState('profile');
  const [profileForm, setProfileForm] = useState<StudentProfileRequest>({
    firstName: '',
    lastName: '',
    bio: '',
    major: '',
    gradYear: '',
    interests: ''
  });
  const [mentors, setMentors] = useState<MentorProfileResponse[]>([]);
  const [bookings, setBookings] = useState<BookingResponse[]>([]);
  const [searchKeyword, setSearchKeyword] = useState('');
  const [selectedMentor, setSelectedMentor] = useState<MentorProfileResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [profileStatus, setProfileStatus] = useState<ProfileStatus>(PROFILE_STATUS.LOADING);
  const [message, setMessage] = useState<Notice>(null);

  useEffect(() => {
    loadProfile();
    loadMentors();
    loadBookings();
  }, []);

  const loadProfile = async () => {
    try {
      const data = await studentService.getMyProfile();
      setProfileForm({
        firstName: data.firstName || '',
        lastName: data.lastName || '',
        bio: data.bio || '',
        major: data.major || '',
        gradYear: data.gradYear || '',
        interests: data.interests || ''
      });
      setProfileStatus(PROFILE_STATUS.READY);
    } catch (error) {
      setProfileStatus(statusAfterLoadError(error));
    }
  };

  const retryProfile = () => {
    setProfileStatus(PROFILE_STATUS.LOADING);
    loadProfile();
  };

  const loadMentors = async () => {
    try {
      const data = await mentorService.searchMentors();
      setMentors(data);
    } catch (error) {
      console.error('Error loading mentors:', error);
    }
  };

  const loadBookings = async () => {
    try {
      const data = await bookingService.getMyBookingsAsStudent();
      setBookings(data);
    } catch (error) {
      console.error('Error loading bookings:', error);
    }
  };

  const handleProfileSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setLoading(true);
    setMessage(null);
    try {
      await studentService.createOrUpdateProfile(profileForm);
      setMessage({ kind: 'success', text: 'Profile updated successfully!' });
      loadProfile();
    } catch (error) {
      setMessage({ kind: 'error', text: getErrorMessage(error, 'Failed to update profile') });
    } finally {
      setLoading(false);
    }
  };

  const handleSearch = async () => {
    try {
      const data = await mentorService.searchMentors({ keyword: searchKeyword });
      setMentors(data);
    } catch (error) {
      console.error('Error searching mentors:', error);
    }
  };

  const handleBooked = () => {
    setSelectedMentor(null);
    setMessage({ kind: 'success', text: 'Session booked!' });
    setActiveTab('bookings');
    loadBookings();
  };

  const handleCancelBooking = async (bookingId: BookingId) => {
    const reason = window.prompt('Cancel this booking? You can tell your mentor why (optional).', '');
    if (reason === null) return;
    try {
      await bookingService.cancelBooking(bookingId, reason.trim());
      setMessage({ kind: 'success', text: 'Booking cancelled' });
    } catch (error) {
      setMessage({ kind: 'error', text: getErrorMessage(error, 'Failed to cancel booking') });
    }
    loadBookings();
  };

  return (
    <div>
      {/* Tabs */}
      <div className="border-b border-gray-200 mb-6">
        <nav className="-mb-px flex space-x-8">
          <button
            onClick={() => setActiveTab('profile')}
            className={`${
              activeTab === 'profile'
                ? 'border-indigo-500 text-indigo-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            } whitespace-nowrap py-4 px-1 border-b-2 font-medium text-sm`}
          >
            My Profile
          </button>
          <button
            onClick={() => setActiveTab('mentors')}
            className={`${
              activeTab === 'mentors'
                ? 'border-indigo-500 text-indigo-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            } whitespace-nowrap py-4 px-1 border-b-2 font-medium text-sm`}
          >
            Find Mentors
          </button>
          <button
            onClick={() => setActiveTab('bookings')}
            className={`${
              activeTab === 'bookings'
                ? 'border-indigo-500 text-indigo-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            } whitespace-nowrap py-4 px-1 border-b-2 font-medium text-sm`}
          >
            My Bookings
          </button>
        </nav>
      </div>

      {message && (
        <div className={`mb-4 p-4 rounded ${message.kind === 'success' ? 'bg-green-50 text-green-800' : 'bg-red-50 text-red-800'}`}>
          {message.text}
        </div>
      )}

      {activeTab === 'profile' && profileStatus !== PROFILE_STATUS.READY && (
        <ProfileUnavailable status={profileStatus} onRetry={retryProfile} />
      )}

      {/* Profile Tab */}
      {activeTab === 'profile' && profileStatus === PROFILE_STATUS.READY && (
        <div className="bg-white shadow rounded-lg p-6">
          <h2 className="text-2xl font-bold mb-6">Student Profile</h2>
          <form onSubmit={handleProfileSubmit} className="space-y-4">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">First Name</label>
                <input
                  type="text"
                  required
                  value={profileForm.firstName}
                  onChange={(e) => setProfileForm({ ...profileForm, firstName: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Last Name</label>
                <input
                  type="text"
                  required
                  value={profileForm.lastName}
                  onChange={(e) => setProfileForm({ ...profileForm, lastName: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
            </div>
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Bio</label>
              <textarea
                rows={3}
                value={profileForm.bio}
                onChange={(e) => setProfileForm({ ...profileForm, bio: e.target.value })}
                className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
              />
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Major</label>
                <input
                  type="text"
                  value={profileForm.major}
                  onChange={(e) => setProfileForm({ ...profileForm, major: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Graduation Year</label>
                <input
                  type="number"
                  value={profileForm.gradYear}
                  onChange={(e) => setProfileForm({ ...profileForm, gradYear: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
            </div>
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Career Interests</label>
              <input
                type="text"
                value={profileForm.interests}
                onChange={(e) => setProfileForm({ ...profileForm, interests: e.target.value })}
                placeholder="e.g., Software Engineering, Data Science"
                className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
              />
            </div>
            <button
              type="submit"
              disabled={loading}
              className="w-full py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-indigo-500 disabled:opacity-50"
            >
              {loading ? 'Saving...' : 'Save Profile'}
            </button>
          </form>
        </div>
      )}

      {/* Find Mentors Tab */}
      {activeTab === 'mentors' && (
        <div>
          <div className="bg-white shadow rounded-lg p-6 mb-6">
            <div className="flex gap-2">
              <input
                type="text"
                value={searchKeyword}
                onChange={(e) => setSearchKeyword(e.target.value)}
                placeholder="Search by name, company, expertise..."
                className="flex-1 px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
              />
              <button
                onClick={handleSearch}
                className="px-6 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-indigo-500"
              >
                Search
              </button>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
            {mentors.map((mentor) => (
              <div key={mentor.mentorId} className="bg-white shadow rounded-lg p-6">
                <div className="flex items-center mb-4">
                  {mentor.photoUrl ? (
                    <img src={mentor.photoUrl} alt={mentor.firstName} className="w-16 h-16 rounded-full mr-4" />
                  ) : (
                    <div className="w-16 h-16 rounded-full bg-indigo-100 flex items-center justify-center mr-4">
                      <span className="text-xl font-bold text-indigo-600">
                        {mentor.firstName?.[0]}{mentor.lastName?.[0]}
                      </span>
                    </div>
                  )}
                  <div>
                    <h3 className="font-bold text-lg">{mentor.firstName} {mentor.lastName}</h3>
                    <p className="text-sm text-gray-600">{mentor.roleTitle}</p>
                  </div>
                </div>
                <p className="text-sm text-gray-700 mb-2">{mentor.company}</p>
                <p className="text-sm text-gray-600 mb-4">{mentor.bio?.substring(0, 100)}...</p>
                {mentor.expertise && (
                  <p className="text-xs text-gray-500 mb-4">
                    <span className="font-semibold">Expertise:</span> {mentor.expertise}
                  </p>
                )}
                <button
                  onClick={() => setSelectedMentor(mentor)}
                  className="w-full py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-indigo-500"
                >
                  Book Session
                </button>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* My Bookings Tab */}
      {activeTab === 'bookings' && (
        <div className="bg-white shadow rounded-lg p-6">
          <h2 className="text-2xl font-bold mb-6">My Bookings</h2>
          {bookings.length === 0 ? (
            <p className="text-gray-600">No bookings yet. Find a mentor to get started!</p>
          ) : (
            <div className="space-y-4">
              {upcomingFirst(bookings).map((booking) => (
                <BookingCard key={booking.bookingId} booking={booking} person={booking.mentor} viewer="STUDENT">
                  {booking.studentMsg && (
                    <p><span className="font-semibold">Your message:</span> {booking.studentMsg}</p>
                  )}
                  {booking.mentorEmail && (
                    <p>
                      <span className="font-semibold">Contact:</span>{' '}
                      <a href={`mailto:${booking.mentorEmail}`} className="text-indigo-600 underline">
                        {booking.mentorEmail}
                      </a>
                    </p>
                  )}
                  {bookingState(booking) === 'Booked' && (canStillCancel(booking) ? (
                    <button
                      onClick={() => handleCancelBooking(booking.bookingId)}
                      className="mt-1 px-3 py-1 text-sm border border-red-300 text-red-700 rounded-md hover:bg-red-50"
                    >
                      Cancel booking
                    </button>
                  ) : (
                    <p className="text-gray-500">
                      It is too late to cancel. If you can&apos;t make it, email your mentor.
                    </p>
                  ))}
                </BookingCard>
              ))}
            </div>
          )}
        </div>
      )}

      {selectedMentor && (
        <BookSessionDialog
          key={selectedMentor.mentorId}
          mentor={selectedMentor}
          onClose={() => setSelectedMentor(null)}
          onBooked={handleBooked}
        />
      )}
    </div>
  );
}

export default StudentDashboard;