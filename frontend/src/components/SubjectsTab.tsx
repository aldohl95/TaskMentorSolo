import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { allSubjectsQuery, KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { SubjectResponse } from '../api/schemas.ts';
import subjectService from '../services/subjectService';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Field from './Field';
import Loaded from './Loaded';

const AFFECTED = [KEYS.subjects, KEYS.adminCourses, KEYS.adminMentors];

function SubjectCard({ subject, onNotice }: { subject: SubjectResponse; onNotice: Notify }) {
  const [newName, setNewName] = useState<string | null>(null);
  const rename = useSave((name: string) => subjectService.rename(subject.subjectId, name), AFFECTED);
  const retire = useSave((retired: boolean) => subjectService.setRetired(subject.subjectId, retired), AFFECTED);

  const handleRename = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (newName === null) return;
    return withNotice(onNotice, 'Failed to rename this subject', async () => {
      const { name } = await rename.mutateAsync(newName.trim());
      setNewName(null);
      return `${subject.name} is now called ${name}.`;
    });
  };

  const handleRetire = () =>
    withNotice(onNotice, 'Failed to change this subject', async () => {
      await retire.mutateAsync(!subject.retired);
      return subject.retired ? `Mentors can ask for ${subject.name} again.` : `${subject.name} takes no new requests.`;
    });

  return (
    <li className="bg-white shadow rounded-lg p-6 space-y-2 text-sm text-gray-700 break-words">
      <h2 className="font-bold text-lg text-gray-900">{subject.name}</h2>
      {subject.retired && <p>Retired: no new requests. Mentors already approved carry on.</p>}
      {newName === null ? (
        <div className="flex gap-2">
          <button type="button" onClick={() => setNewName(subject.name)} className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300">
            Rename
          </button>
          <button type="button" disabled={retire.isPending} onClick={handleRetire} className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300 disabled:opacity-50">
            {subject.retired ? 'Bring back' : 'Retire'}
          </button>
        </div>
      ) : (
        <form onSubmit={handleRename} className="space-y-2">
          <Field label="Name *">
            <input
              required
              maxLength={100}
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              className={INPUT_CLASS}
            />
          </Field>
          <div className="flex gap-2">
            <button type="button" onClick={() => setNewName(null)} className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300">
              Back
            </button>
            <button type="submit" disabled={rename.isPending} className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50">
              Save name
            </button>
          </div>
        </form>
      )}
    </li>
  );
}

function SubjectsTab({ onNotice }: { onNotice: Notify }) {
  const subjects = useQuery(allSubjectsQuery);
  const [name, setName] = useState('');
  const create = useSave(subjectService.create, AFFECTED);

  const handleAdd = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to add this subject', async () => {
      const added = await create.mutateAsync(name.trim());
      setName('');
      return `${added.name} was added.`;
    });
  };

  return (
    <Loaded query={subjects} what="subjects">
      {(loaded) => (
        <div className="space-y-4">
          <form onSubmit={handleAdd} className="bg-white shadow rounded-lg p-6 flex items-end gap-2">
            <Field label="New subject *">
              <input
                required
                maxLength={100}
                value={name}
                onChange={(e) => setName(e.target.value)}
                placeholder="e.g., Math"
                className={INPUT_CLASS}
              />
            </Field>
            <button type="submit" disabled={create.isPending} className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700 disabled:opacity-50">
              Add subject
            </button>
          </form>
          {loaded.length === 0 ? (
            <p className="text-gray-600">No subjects yet. Mentors can ask for courses once you add one.</p>
          ) : (
            <ul className="space-y-4">
              {loaded.map((subject) => (
                <SubjectCard key={subject.subjectId} subject={subject} onNotice={onNotice} />
              ))}
            </ul>
          )}
        </div>
      )}
    </Loaded>
  );
}

export default SubjectsTab;
