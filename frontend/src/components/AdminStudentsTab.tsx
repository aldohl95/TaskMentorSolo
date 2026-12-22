import { useState, type FormEvent } from 'react';
import { KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { AdminStudentResponse } from '../api/schemas.ts';
import adminStudentService from '../services/adminStudentService';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Field from './Field';

const displayName = ({ firstName, lastName, email }: AdminStudentResponse) =>
  [firstName, lastName].filter((part) => part && part.trim()).join(' ') || email;

function ChangeCollegeId({ student, onNotice, onChanged }: {
  student: AdminStudentResponse;
  onNotice: Notify;
  onChanged: (student: AdminStudentResponse) => void;
}) {
  const [collegeId, setCollegeId] = useState('');
  const [reason, setReason] = useState('');
  const change = useSave(
    () => adminStudentService.changeCollegeId(student.studentId, collegeId, reason.trim()),
    [KEYS.toSettle]
  );

  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to change the college ID', async () => {
      const changed = await change.mutateAsync(undefined);
      onChanged(changed);
      setCollegeId('');
      setReason('');
      return `${displayName(changed)}'s college ID is now ${changed.collegeId}.`;
    });
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-2 pt-2">
      <Field label="New college ID *">
        <input
          required
          inputMode="numeric"
          pattern="[0-9]{9}"
          maxLength={9}
          value={collegeId}
          onChange={(e) => setCollegeId(e.target.value)}
          className={INPUT_CLASS}
        />
      </Field>
      <Field label="Reason *">
        <textarea
          rows={2}
          required
          maxLength={500}
          value={reason}
          onChange={(e) => setReason(e.target.value)}
          className={INPUT_CLASS}
        />
      </Field>
      <button
        type="submit"
        disabled={change.isPending}
        className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
      >
        Change college ID
      </button>
    </form>
  );
}

function AdminStudentsTab({ onNotice }: { onNotice: Notify }) {
  const [email, setEmail] = useState('');
  const [found, setFound] = useState<AdminStudentResponse | null>(null);
  const find = useSave(adminStudentService.find, []);

  const handleFind = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    onNotice(null);
    try {
      setFound(await find.mutateAsync(email));
    } catch (error) {
      setFound(null);
      onNotice({ kind: 'error', text: getErrorMessage(error, 'Failed to find the student') });
    }
  };

  return (
    <div className="bg-white shadow rounded-lg p-6 space-y-4">
      <form onSubmit={handleFind} className="flex flex-wrap items-end gap-2">
        <div className="flex-1 min-w-48">
          <Field label="Student email">
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="Their whole email address"
              className={INPUT_CLASS}
            />
          </Field>
        </div>
        <button
          type="submit"
          disabled={find.isPending}
          className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50"
        >
          Find
        </button>
      </form>
      {found && (
        <div className="space-y-1 text-sm text-gray-700">
          <h2 className="font-bold text-lg text-gray-900">{displayName(found)}</h2>
          <p>{found.email}</p>
          <p>College ID: {found.collegeId ?? 'none'}</p>
          {found.changes.length > 0 && (
            <ul className="list-disc pl-5">
              {found.changes.map((change, index) => (
                <li key={index}>{change.oldId ?? 'none'} → {change.newId}: {change.reason}</li>
              ))}
            </ul>
          )}
          <ChangeCollegeId key={found.studentId} student={found} onNotice={onNotice} onChanged={setFound} />
        </div>
      )}
    </div>
  );
}

export default AdminStudentsTab;
