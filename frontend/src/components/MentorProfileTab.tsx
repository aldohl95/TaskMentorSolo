import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { KEYS, mentorProfileQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { MentorProfileRequest, MentorProfileResponse } from '../api/schemas.ts';
import mentorService from '../services/mentorService';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Loaded from './Loaded';

const toForm = (profile: MentorProfileResponse | null): MentorProfileRequest => ({
  firstName: profile?.firstName ?? '',
  lastName: profile?.lastName ?? '',
  bio: profile?.bio ?? '',
  roleTitle: profile?.roleTitle ?? '',
  company: profile?.company ?? '',
  yrsExp: profile?.yrsExp ?? '',
  industries: profile?.industries ?? '',
  expertise: profile?.expertise ?? '',
  photoUrl: profile?.photoUrl ?? ''
});

interface ProfileFormProps {
  profile: MentorProfileResponse | null;
  onNotice: Notify;
}

function ProfileForm({ profile, onNotice }: ProfileFormProps) {
  const [form, setForm] = useState(() => toForm(profile));
  const save = useSave(mentorService.createOrUpdateProfile, [KEYS.mentorProfile]);

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to update profile', async () => {
      setForm(toForm(await save.mutateAsync(form)));
      return 'Profile updated successfully!';
    });
  };

  return (
    <div className="bg-white shadow rounded-lg p-6">
      <h2 className="text-2xl font-bold mb-6">Mentor Profile</h2>
      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">First Name *</label>
            <input
              type="text"
              required
              value={form.firstName}
              onChange={(e) => setForm({ ...form, firstName: e.target.value })}
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Last Name *</label>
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
            <label className="block text-sm font-medium text-gray-700 mb-1">Role Title *</label>
            <input
              type="text"
              required
              value={form.roleTitle}
              onChange={(e) => setForm({ ...form, roleTitle: e.target.value })}
              placeholder="e.g., Senior Software Engineer"
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Company *</label>
            <input
              type="text"
              required
              value={form.company}
              onChange={(e) => setForm({ ...form, company: e.target.value })}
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
              value={form.yrsExp}
              onChange={(e) => setForm({ ...form, yrsExp: e.target.value })}
              placeholder="e.g., 5-7 years"
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
            />
          </div>
          <div>
            <label className="block text-sm font-medium text-gray-700 mb-1">Industries</label>
            <input
              type="text"
              value={form.industries}
              onChange={(e) => setForm({ ...form, industries: e.target.value })}
              placeholder="e.g., Tech, Finance"
              className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
            />
          </div>
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Expertise</label>
          <input
            type="text"
            value={form.expertise}
            onChange={(e) => setForm({ ...form, expertise: e.target.value })}
            placeholder="e.g., Backend Development, System Design"
            className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
          />
        </div>
        <div>
          <label className="block text-sm font-medium text-gray-700 mb-1">Photo URL</label>
          <input
            type="url"
            value={form.photoUrl}
            onChange={(e) => setForm({ ...form, photoUrl: e.target.value })}
            placeholder="https://example.com/photo.jpg"
            className="w-full px-3 py-2 border border-gray-300 rounded-md focus:outline-none focus:ring-indigo-500 focus:border-indigo-500"
          />
        </div>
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

function MentorProfileTab({ onNotice }: { onNotice: Notify }) {
  const profile = useQuery(mentorProfileQuery);
  return (
    <Loaded query={profile} what="your profile">
      {(data) => <ProfileForm profile={data} onNotice={onNotice} />}
    </Loaded>
  );
}

export default MentorProfileTab;
