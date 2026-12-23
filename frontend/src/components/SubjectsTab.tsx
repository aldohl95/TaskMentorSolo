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
import { CARD, MAIN_BUTTON, QUIET_BUTTON, SECTION_TITLE } from '../utils/styles';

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
    <li className="py-4 border-t border-line first:border-t-0 flex flex-wrap items-center justify-between gap-3 break-words">
      <div className="flex-1 basis-32 min-w-0">
        <h3 className="text-lg font-bold">{subject.name}</h3>
      </div>
      {newName === null ? (
        <div className="flex gap-2">
          <button type="button" onClick={() => setNewName(subject.name)} className={QUIET_BUTTON}>
            Rename
          </button>
          <button type="button" disabled={retire.isPending} onClick={handleRetire} className={QUIET_BUTTON}>
            {subject.retired ? 'Bring back' : 'Retire'}
          </button>
        </div>
      ) : (
        <form onSubmit={handleRename} className="w-full space-y-3">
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
            <button type="button" onClick={() => setNewName(null)} className={QUIET_BUTTON}>
              Back
            </button>
            <button type="submit" disabled={rename.isPending} className={MAIN_BUTTON}>
              Save name
            </button>
          </div>
        </form>
      )}
      {subject.retired && (
        <p className="w-full text-mauve">Retired: no new requests. Mentors already approved carry on.</p>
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
    <section className="space-y-3.5 min-w-0">
      <h2 className={SECTION_TITLE}>Subjects</h2>
      <Loaded query={subjects} what="subjects">
        {(loaded) => (
          <div className="space-y-5">
            {loaded.length === 0 ? (
              <p>No subjects yet. Mentors can ask for courses once you add one.</p>
            ) : (
              <ul className={`${CARD} py-1!`}>
                {loaded.map((subject) => (
                  <SubjectCard key={subject.subjectId} subject={subject} onNotice={onNotice} />
                ))}
              </ul>
            )}
            <form onSubmit={handleAdd} className={`${CARD} space-y-4`}>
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
              <button type="submit" disabled={create.isPending} className={MAIN_BUTTON}>Add subject</button>
            </form>
          </div>
        )}
      </Loaded>
    </section>
  );
}

export default SubjectsTab;
