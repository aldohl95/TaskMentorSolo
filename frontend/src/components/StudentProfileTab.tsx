import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { KEYS, studentProfileQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { OwnStudentProfileResponse, StudentProfileRequest } from '../api/schemas.ts';
import studentService from '../services/studentService';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import { INPUT_CLASS } from '../utils/inputClass';
import Field from './Field';
import Loaded from './Loaded';

const toForm = (profile: OwnStudentProfileResponse | null): StudentProfileRequest => ({
  firstName: profile?.firstName ?? '',
  lastName: profile?.lastName ?? '',
  bio: profile?.bio ?? '',
  major: profile?.major ?? '',
  gradYear: profile?.gradYear ?? '',
  interests: profile?.interests ?? '',
  collegeId: profile?.collegeId ?? ''
});

interface ProfileFormProps {
  profile: OwnStudentProfileResponse | null;
  onNotice: Notify;
}

function ProfileForm({ profile, onNotice }: ProfileFormProps) {
  const [form, setForm] = useState(() => toForm(profile));
  const save = useSave(studentService.createOrUpdateProfile, [KEYS.studentProfile]);

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to update profile', async () => {
      setForm(toForm(await save.mutateAsync(form)));
      return 'Profile updated successfully!';
    });
  };

  return (
    <div className="bg-white shadow rounded-lg p-6">
      <h2 className="text-2xl font-bold mb-6">Student Profile</h2>
      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">First Name</label>
            <input
              type="text"
              required
              value={form.firstName}
              onChange={(e) => setForm({ ...form, firstName: e.target.value })}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Last Name</label>
            <input
              type="text"
              required
              value={form.lastName}
              onChange={(e) => setForm({ ...form, lastName: e.target.value })}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
            />
          </div>
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Bio</label>
          <textarea
            rows={3}
            value={form.bio}
            onChange={(e) => setForm({ ...form, bio: e.target.value })}
            className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
          />
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Major</label>
            <input
              type="text"
              value={form.major}
              onChange={(e) => setForm({ ...form, major: e.target.value })}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Graduation Year</label>
            <input
              type="number"
              value={form.gradYear}
              onChange={(e) => setForm({ ...form, gradYear: e.target.value })}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
            />
          </div>
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Career Interests</label>
          <input
            type="text"
            value={form.interests}
            onChange={(e) => setForm({ ...form, interests: e.target.value })}
            placeholder="e.g., Software Engineering, Data Science"
            className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
          />
        </div>
        <Field label="College ID (for tutoring)">
          <input
            inputMode="numeric"
            pattern="[0-9]{9}"
            maxLength={9}
            title="Exactly 9 digits"
            value={form.collegeId}
            onChange={(e) => setForm({ ...form, collegeId: e.target.value.trim() })}
            className={INPUT_CLASS}
          />
        </Field>
        <p className="text-sm text-gray-600">
          Needed to book tutoring or check in at a drop-in. Only you, staff and your tutors' hours reports show it.
        </p>
        <button
          type="submit"
          disabled={save.isPending}
          className="w-full py-2 px-4 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 focus:outline-none focus:ring-2 focus:ring-indigo-500 disabled:opacity-50"
        >
          {save.isPending ? 'Saving...' : 'Save Profile'}
        </button>
      </form>
    </div>
  );
}

function StudentProfileTab({ onNotice }: { onNotice: Notify }) {
  const profile = useQuery(studentProfileQuery);
  return (
    <Loaded query={profile} what="your profile">
      {(data) => <ProfileForm profile={data} onNotice={onNotice} />}
    </Loaded>
  );
}

export default StudentProfileTab;
