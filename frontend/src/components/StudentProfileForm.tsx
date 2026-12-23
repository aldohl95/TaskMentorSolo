import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent, type InputHTMLAttributes } from 'react';
import { KEYS, studentProfileQuery } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { OwnStudentProfileResponse, StudentProfileRequest } from '../api/schemas.ts';
import studentService from '../services/studentService';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import { INPUT_CLASS } from '../utils/inputClass';
import { CARD, MAIN_BUTTON } from '../utils/styles';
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

  const text = (key: 'firstName' | 'lastName' | 'major' | 'interests', label: string, props: InputHTMLAttributes<HTMLInputElement> = {}) => (
    <Field label={label}>
      <input
        type="text"
        value={form[key]}
        onChange={(e) => setForm({ ...form, [key]: e.target.value })}
        className={INPUT_CLASS}
        {...props}
      />
    </Field>
  );

  return (
    <form onSubmit={handleSubmit} className={`${CARD} space-y-5`}>
      <div className="grid sm:grid-cols-2 gap-4">
        {text('firstName', 'First name', { required: true, autoComplete: 'given-name' })}
        {text('lastName', 'Last name', { required: true, autoComplete: 'family-name' })}
      </div>
      <Field label="Bio">
        <textarea
          rows={3}
          value={form.bio}
          onChange={(e) => setForm({ ...form, bio: e.target.value })}
          className={INPUT_CLASS}
        />
      </Field>
      <div className="grid sm:grid-cols-2 gap-4">
        {text('major', 'Major')}
        <Field label="Graduation year">
          <input
            type="number"
            value={form.gradYear}
            onChange={(e) => setForm({ ...form, gradYear: e.target.value })}
            className={INPUT_CLASS}
          />
        </Field>
      </div>
      {text('interests', 'Career interests', { placeholder: 'e.g., Software Engineering, Data Science' })}
      <div className="space-y-1.5">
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
        <p className="text-[0.9375rem] text-mauve">
          Needed to book tutoring or check in at a drop-in. Only you, staff and your tutors' hours reports show it.
        </p>
      </div>
      <button type="submit" disabled={save.isPending} className={MAIN_BUTTON}>
        {save.isPending ? 'Saving...' : 'Save Profile'}
      </button>
    </form>
  );
}

function StudentProfileForm({ onNotice }: { onNotice: Notify }) {
  const profile = useQuery(studentProfileQuery);
  return (
    <Loaded query={profile} what="your profile">
      {(data) => <ProfileForm profile={data} onNotice={onNotice} />}
    </Loaded>
  );
}

export default StudentProfileForm;
