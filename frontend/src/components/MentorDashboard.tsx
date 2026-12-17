import { useState, useEffect, type FormEvent } from 'react';
import mentorService from '../services/mentorService';
import taskService from '../services/taskService';
import bookingService from '../services/bookingService';
import getErrorMessage from '../utils/errorMessage';
import type { Notice } from '../utils/notice';
import { upcomingFirst } from '../utils/bookings';
import { PROFILE_STATUS, statusAfterLoadError, type ProfileStatus } from '../utils/profileStatus';
import { isCategory, type BookingResponse, type Category, type MentorProfileRequest, type TaskId, type TaskResponse } from '../api/schemas.ts';
import AvailabilityTab from './AvailabilityTab';
import BookingCard from './BookingCard';
import ProfileUnavailable from './ProfileUnavailable';

function MentorDashboard() {
  const [activeTab, setActiveTab] = useState('profile');
  const [profileForm, setProfileForm] = useState<MentorProfileRequest>({
    firstName: '',
    lastName: '',
    bio: '',
    roleTitle: '',
    company: '',
    yrsExp: '',
    industries: '',
    expertise: '',
    photoUrl: ''
  });
  const [tasks, setTasks] = useState<TaskResponse[]>([]);
  const [taskForm, setTaskForm] = useState<{ title: string; description: string; duration: string; category: Category }>({
    title: '',
    description: '',
    duration: '',
    category: 'RESUME_REVIEW'
  });
  const [bookings, setBookings] = useState<BookingResponse[]>([]);
  const [editingTask, setEditingTask] = useState<TaskResponse | null>(null);
  const [loading, setLoading] = useState(false);
  const [profileStatus, setProfileStatus] = useState<ProfileStatus>(PROFILE_STATUS.LOADING);
  const [message, setMessage] = useState<Notice>(null);

  useEffect(() => {
    loadProfile();
    loadBookings();
  }, []);

  const loadProfile = async () => {
    try {
      const data = await mentorService.getMyProfile();
      setProfileForm({
        firstName: data.firstName || '',
        lastName: data.lastName || '',
        bio: data.bio || '',
        roleTitle: data.roleTitle || '',
        company: data.company || '',
        yrsExp: data.yrsExp || '',
        industries: data.industries || '',
        expertise: data.expertise || '',
        photoUrl: data.photoUrl || ''
      });
      setTasks(data.tasks || []);
      setProfileStatus(PROFILE_STATUS.READY);
    } catch (error) {
      setProfileStatus(statusAfterLoadError(error));
    }
  };

  const retryProfile = () => {
    setProfileStatus(PROFILE_STATUS.LOADING);
    loadProfile();
  };

  const loadBookings = async () => {
    try {
      const data = await bookingService.getMyBookingsAsMentor();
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
      await mentorService.createOrUpdateProfile(profileForm);
      setMessage({ kind: 'success', text: 'Profile updated successfully!' });
      loadProfile();
    } catch (error) {
      setMessage({ kind: 'error', text: getErrorMessage(error, 'Failed to update profile') });
    } finally {
      setLoading(false);
    }
  };

  const handleTaskSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setLoading(true);
    setMessage(null);
    try {
      if (editingTask) {
        await taskService.updateTask(editingTask.taskId, {
          ...taskForm,
          duration: parseInt(taskForm.duration)
        });
        setMessage({ kind: 'success', text: 'Task updated successfully!' });
      } else {
        await taskService.createTask({
          ...taskForm,
          duration: parseInt(taskForm.duration)
        });
        setMessage({ kind: 'success', text: 'Task created successfully!' });
      }
      setTaskForm({ title: '', description: '', duration: '', category: 'RESUME_REVIEW' });
      setEditingTask(null);
      loadProfile();
    } catch (error) {
      setMessage({ kind: 'error', text: getErrorMessage(error, 'Failed to save task') });
    } finally {
      setLoading(false);
    }
  };

  const handleDeleteTask = async (taskId: TaskId) => {
    if (!window.confirm('Are you sure you want to delete this task?')) return;
    try {
      await taskService.deleteTask(taskId);
      setMessage({ kind: 'success', text: 'Task deleted successfully!' });
      loadProfile();
    } catch (error) {
      setMessage({ kind: 'error', text: getErrorMessage(error, 'Failed to delete task') });
    }
  };

  const handleEditTask = (task: TaskResponse) => {
    setEditingTask(task);
    setTaskForm({
      title: task.title,
      description: task.description,
      duration: task.duration.toString(),
      category: task.category
    });
    setActiveTab('tasks');
  };

  return (
    <div>
      {/* Tabs */}
      <div className="border-b border-gray-200 mb-6">
        <nav className="-mb-px flex space-x-8 overflow-x-auto">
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
            onClick={() => setActiveTab('tasks')}
            className={`${
              activeTab === 'tasks'
                ? 'border-indigo-500 text-indigo-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            } whitespace-nowrap py-4 px-1 border-b-2 font-medium text-sm`}
          >
            My Tasks
          </button>
          <button
            onClick={() => {
              setMessage(null);
              setActiveTab('availability');
            }}
            className={`${
              activeTab === 'availability'
                ? 'border-indigo-500 text-indigo-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            } whitespace-nowrap py-4 px-1 border-b-2 font-medium text-sm`}
          >
            Availability
          </button>
          <button
            onClick={() => setActiveTab('bookings')}
            className={`${
              activeTab === 'bookings'
                ? 'border-indigo-500 text-indigo-600'
                : 'border-transparent text-gray-500 hover:text-gray-700 hover:border-gray-300'
            } whitespace-nowrap py-4 px-1 border-b-2 font-medium text-sm`}
          >
            Bookings
          </button>
        </nav>
      </div>

      {message && (
        <div className={`mb-4 p-4 rounded ${message.kind === 'success' ? 'bg-green-50 text-green-800' : 'bg-red-50 text-red-800'}`}>
          {message.text}
        </div>
      )}

      {(activeTab === 'profile' || activeTab === 'tasks') && profileStatus !== PROFILE_STATUS.READY && (
        <ProfileUnavailable status={profileStatus} onRetry={retryProfile} />
      )}

      {/* Profile Tab */}
      {activeTab === 'profile' && profileStatus === PROFILE_STATUS.READY && (
        <div className="bg-white shadow rounded-lg p-6">
          <h2 className="text-2xl font-bold mb-6">Mentor Profile</h2>
          <form onSubmit={handleProfileSubmit} className="space-y-4">
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">First Name *</label>
                <input
                  type="text"
                  required
                  value={profileForm.firstName}
                  onChange={(e) => setProfileForm({ ...profileForm, firstName: e.target.value })}
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Last Name *</label>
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
                <label className="block text-sm font-medium text-gray-700 mb-1">Role Title *</label>
                <input
                  type="text"
                  required
                  value={profileForm.roleTitle}
                  onChange={(e) => setProfileForm({ ...profileForm, roleTitle: e.target.value })}
                  placeholder="e.g., Senior Software Engineer"
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Company *</label>
                <input
                  type="text"
                  required
                  value={profileForm.company}
                  onChange={(e) => setProfileForm({ ...profileForm, company: e.target.value })}
                  placeholder="e.g., Google"
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
            </div>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Years of Experience</label>
                <input
                  type="text"
                  value={profileForm.yrsExp}
                  onChange={(e) => setProfileForm({ ...profileForm, yrsExp: e.target.value })}
                  placeholder="e.g., 5-7 years"
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Industries</label>
                <input
                  type="text"
                  value={profileForm.industries}
                  onChange={(e) => setProfileForm({ ...profileForm, industries: e.target.value })}
                  placeholder="e.g., Tech, Finance"
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
            </div>
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Expertise</label>
              <input
                type="text"
                value={profileForm.expertise}
                onChange={(e) => setProfileForm({ ...profileForm, expertise: e.target.value })}
                placeholder="e.g., Backend Development, System Design"
                className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
              />
            </div>
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">Photo URL</label>
              <input
                type="url"
                value={profileForm.photoUrl}
                onChange={(e) => setProfileForm({ ...profileForm, photoUrl: e.target.value })}
                placeholder="https://example.com/photo.jpg"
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

      {/* Tasks Tab */}
      {activeTab === 'tasks' && profileStatus === PROFILE_STATUS.READY && (
        <div>
          <div className="bg-white shadow rounded-lg p-6 mb-6">
            <h2 className="text-2xl font-bold mb-6">{editingTask ? 'Edit Task' : 'Create New Task'}</h2>
            <form onSubmit={handleTaskSubmit} className="space-y-4">
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Title *</label>
                <input
                  type="text"
                  required
                  value={taskForm.title}
                  onChange={(e) => setTaskForm({ ...taskForm, title: e.target.value })}
                  placeholder="e.g., Resume Review Session"
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
              <div>
                <label className="block text-sm font-medium text-gray-700 mb-1">Description *</label>
                <textarea
                  rows={3}
                  required
                  value={taskForm.description}
                  onChange={(e) => setTaskForm({ ...taskForm, description: e.target.value })}
                  placeholder="Describe what this session includes..."
                  className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                />
              </div>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Duration (minutes) *</label>
                  <input
                    type="number"
                    required
                    value={taskForm.duration}
                    onChange={(e) => setTaskForm({ ...taskForm, duration: e.target.value })}
                    placeholder="e.g., 30"
                    className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                  />
                </div>
                <div>
                  <label className="block text-sm font-medium text-gray-700 mb-1">Category *</label>
                  <select
                    required
                    value={taskForm.category}
                    onChange={(e) => {
                      const category = e.target.value;
                      if (isCategory(category)) setTaskForm({ ...taskForm, category });
                    }}
                    className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
                  >
                    <option value="RESUME_REVIEW">Resume Review</option>
                    <option value="MOCK_INTERVIEW">Mock Interview</option>
                    <option value="CAREER_ADVICE">Career Advice</option>
                  </select>
                </div>
              </div>
              <div className="flex gap-2">
                {editingTask && (
                  <button
                    type="button"
                    onClick={() => {
                      setEditingTask(null);
                      setTaskForm({ title: '', description: '', duration: '', category: 'RESUME_REVIEW' });
                    }}
                    className="flex-1 py-2 px-4 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300"
                  >
                    Cancel
                  </button>
                )}
                <button
                  type="submit"
                  disabled={loading}
                  className="flex-1 py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
                >
                  {loading ? 'Saving...' : editingTask ? 'Update Task' : 'Create Task'}
                </button>
              </div>
            </form>
          </div>

          <div className="bg-white shadow rounded-lg p-6">
            <h2 className="text-2xl font-bold mb-6">Your Tasks</h2>
            {tasks.length === 0 ? (
              <p className="text-gray-600">No tasks yet. Create one to get started!</p>
            ) : (
              <div className="space-y-4">
                {tasks.map((task) => (
                  <div key={task.taskId} className="border border-gray-200 rounded-lg p-4">
                    <div className="flex justify-between items-start">
                      <div className="flex-1">
                        <h3 className="font-bold text-lg">{task.title}</h3>
                        <p className="text-sm text-gray-600 mb-2">{task.description}</p>
                        <div className="flex gap-4 text-sm text-gray-700">
                          <span><span className="font-semibold">Duration:</span> {task.duration} min</span>
                          <span><span className="font-semibold">Category:</span> {task.category.replace('_', ' ')}</span>
                        </div>
                      </div>
                      <div className="flex gap-2 ml-4">
                        <button
                          onClick={() => handleEditTask(task)}
                          className="px-3 py-1 bg-blue-600 text-white rounded hover:bg-blue-700 text-sm"
                        >
                          Edit
                        </button>
                        <button
                          onClick={() => handleDeleteTask(task.taskId)}
                          className="px-3 py-1 bg-red-600 text-white rounded hover:bg-red-700 text-sm"
                        >
                          Delete
                        </button>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {activeTab === 'availability' && <AvailabilityTab onSessionCancelled={loadBookings} />}

      {/* Bookings Tab */}
      {activeTab === 'bookings' && (
        <div className="bg-white shadow rounded-lg p-6">
          <h2 className="text-2xl font-bold mb-6">Bookings</h2>
          {bookings.length === 0 ? (
            <p className="text-gray-600">No bookings yet.</p>
          ) : (
            <div className="space-y-4">
              {upcomingFirst(bookings).map((booking) => (
                <BookingCard key={booking.bookingId} booking={booking} person={booking.student} viewer="MENTOR">
                  {booking.student.major && (
                    <p><span className="font-semibold">Major:</span> {booking.student.major}</p>
                  )}
                  {booking.studentMsg && (
                    <p><span className="font-semibold">Message:</span> {booking.studentMsg}</p>
                  )}
                  {booking.studentEmail && (
                    <p>
                      <span className="font-semibold">Contact:</span>{' '}
                      <a href={`mailto:${booking.studentEmail}`} className="text-indigo-600 underline">
                        {booking.studentEmail}
                      </a>
                    </p>
                  )}
                </BookingCard>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
}

export default MentorDashboard;