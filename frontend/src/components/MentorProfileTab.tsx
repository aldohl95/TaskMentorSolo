import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { KEYS, mentorProfileQuery } from '../api/queries.ts';
import useAuth from '../auth/useAuth';
import useSave from '../api/useSave.ts';
import type { MentorProfileRequest, OwnMentorProfileResponse, Standing } from '../api/schemas.ts';
import mentorService from '../services/mentorService';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import { INPUT_CLASS } from '../utils/inputClass';
import { STANDING_LABEL } from '../utils/standing';
import ApprovalBanner from './ApprovalBanner';
import Field from './Field';
import Loaded from './Loaded';
import StandingSelect from './StandingSelect';

type ProfileForm = Omit<MentorProfileRequest, 'standing' | 'refusalReasonSeen'> & { standing: Standing | '' };

const toForm = (profile: OwnMentorProfileResponse | null): ProfileForm => ({
  firstName: profile?.firstName ?? '',
  lastName: profile?.lastName ?? '',
  bio: profile?.bio ?? '',
  standing: profile?.standing ?? '',
  major: profile?.major ?? '',
  gradYear: profile?.gradYear ?? '',
  department: profile?.department ?? '',
  roleTitle: profile?.roleTitle ?? '',
  company: profile?.company ?? '',
  yrsExp: profile?.yrsExp ?? '',
  industries: profile?.industries ?? '',
  expertise: profile?.expertise ?? '',
  photoUrl: profile?.photoUrl ?? ''
});

const toRequest = (
  form: ProfileForm,
  standing: Standing,
  profile: OwnMentorProfileResponse | null
): MentorProfileRequest => ({
  ...form,
  standing,
  major: standing === 'STUDENT' ? form.major : '',
  gradYear: standing === 'STUDENT' ? form.gradYear : '',
  department: standing === 'PROFESSOR' ? form.department : '',
  roleTitle: standing === 'PROFESSIONAL' ? form.roleTitle : '',
  company: standing === 'PROFESSIONAL' ? form.company : '',
  refusalReasonSeen: profile?.refusalReason ?? null
});

interface ProfileFormProps {
  profile: OwnMentorProfileResponse | null;
  mode: 'edit' | 'apply';
  onNotice: Notify;
  onApplied?: () => void;
}

export function MentorProfileForm({ profile, mode, onNotice, onApplied }: ProfileFormProps) {
  const [form, setForm] = useState(() => toForm(profile));
  const save = useSave(mentorService.createOrUpdateProfile, [KEYS.mentorProfile]);

  const approved = profile?.approvalStatus === 'APPROVED';
  const refused = profile?.approvalStatus === 'REFUSED';
  const { user } = useAuth();
  const applying = mode === 'apply';
  const peerOnly = !approved && (applying || (user?.roles.includes('STUDENT') ?? false));
  const standing = approved ? profile.standing : peerOnly ? 'STUDENT' : form.standing;

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (!standing) return;
    return withNotice(onNotice, 'Failed to update profile', async () => {
      setForm(toForm(await save.mutateAsync(toRequest(form, standing, profile))));
      if (applying) {
        onApplied?.();
        return 'You applied to tutor. An admin will review your profile.';
      }
      return 'Profile updated successfully!';
    });
  };

  return (
    <div className="bg-white shadow rounded-lg p-6">
      <h2 className="text-2xl font-bold mb-6">{applying ? 'Apply to Tutor' : 'Mentor Profile'}</h2>
      {!applying && <ApprovalBanner profile={profile} />}
      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          <Field label="First Name *">
            <input
              type="text"
              required
              value={form.firstName}
              onChange={(e) => setForm({ ...form, firstName: e.target.value })}
              className={INPUT_CLASS}
            />
          </Field>
          <Field label="Last Name *">
            <input
              type="text"
              required
              value={form.lastName}
              onChange={(e) => setForm({ ...form, lastName: e.target.value })}
              className={INPUT_CLASS}
            />
          </Field>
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
        {peerOnly ? (
          <p className="text-sm text-gray-700">You apply as a student, shown to others as a Peer.</p>
        ) : approved ? (
          <p className="text-sm text-gray-700">
            <span className="font-semibold">Standing:</span> {STANDING_LABEL[profile.standing]}. Ask an admin to change it.
          </p>
        ) : (
          <StandingSelect
            label="I am a *"
            value={form.standing}
            onChange={(chosen) => setForm({ ...form, standing: chosen })}
          />
        )}
        {standing === 'STUDENT' && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <Field label="Major *">
              <input
                required
                maxLength={100}
                value={form.major}
                onChange={(e) => setForm({ ...form, major: e.target.value })}
                className={INPUT_CLASS}
              />
            </Field>
            <Field label="Graduation year *">
              <input
                type="number"
                required
                min={1990}
                max={2100}
                value={form.gradYear}
                onChange={(e) => setForm({ ...form, gradYear: e.target.value })}
                className={INPUT_CLASS}
              />
            </Field>
          </div>
        )}
        {standing === 'PROFESSOR' && (
          <Field label="Department *">
            <input
              required
              maxLength={100}
              value={form.department}
              onChange={(e) => setForm({ ...form, department: e.target.value })}
              className={INPUT_CLASS}
            />
          </Field>
        )}
        {standing === 'PROFESSIONAL' && (
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
            <Field label="Role title *">
              <input
                required
                maxLength={100}
                value={form.roleTitle}
                onChange={(e) => setForm({ ...form, roleTitle: e.target.value })}
                placeholder="e.g., Senior Software Engineer"
                className={INPUT_CLASS}
              />
            </Field>
            <Field label="Company *">
              <input
                required
                maxLength={100}
                value={form.company}
                onChange={(e) => setForm({ ...form, company: e.target.value })}
                placeholder="e.g., Google"
                className={INPUT_CLASS}
              />
            </Field>
          </div>
        )}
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
          {save.isPending ? 'Saving...' : applying ? 'Apply to tutor' : refused ? 'Save and send again' : 'Save Profile'}
        </button>
      </form>
    </div>
  );
}

function MentorProfileTab({ onNotice }: { onNotice: Notify }) {
  const profile = useQuery(mentorProfileQuery);
  return (
    <Loaded query={profile} what="your profile">
      {(data) =>
        data?.approvalStatus === 'REMOVED' ? (
          <ApprovalBanner profile={data} />
        ) : (
          <MentorProfileForm profile={data} mode="edit" onNotice={onNotice} />
        )
      }
    </Loaded>
  );
}

export default MentorProfileTab;
