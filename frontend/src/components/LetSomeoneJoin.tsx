import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { allowedEmailsQuery, KEYS } from '../api/queries.ts';
import useSave from '../api/useSave.ts';
import type { AllowedEmailResponse } from '../api/schemas.ts';
import allowedEmailService from '../services/allowedEmailService';
import { campusDate } from '../utils/campusTime';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import withNotice from '../utils/withNotice';
import Field from './Field';
import Loaded from './Loaded';
import { LIST_CARD, LIST_ROW, MAIN_BUTTON, QUIET_BUTTON, SECTION_TITLE } from '../utils/styles';

function AllowedEmailRow({ allowed, onNotice }: { allowed: AllowedEmailResponse; onNotice: Notify }) {
  const remove = useSave(() => allowedEmailService.remove(allowed.allowedEmailId), [KEYS.allowedEmails]);

  const handleRemove = () =>
    withNotice(onNotice, 'Failed to remove this address', async () => {
      await remove.mutateAsync(undefined);
      return allowed.signedUp
        ? `${allowed.email} is off the list. Their account still works.`
        : `${allowed.email} can no longer sign up.`;
    });

  return (
    <li className={`${LIST_ROW} flex flex-wrap items-center justify-between gap-3 break-words`}>
      <div className="flex-1 basis-48 min-w-0">
        <p className="font-semibold">{allowed.email}</p>
        <p className="text-mauve">
          Added {campusDate(allowed.addedAt)}. {allowed.signedUp ? 'Signed up.' : 'Not signed up yet.'}
        </p>
      </div>
      <button
        type="button"
        aria-label={`Remove ${allowed.email}`}
        disabled={remove.isPending}
        onClick={handleRemove}
        className={QUIET_BUTTON}
      >
        Remove
      </button>
    </li>
  );
}

function LetSomeoneJoin({ onNotice }: { onNotice: Notify }) {
  const [email, setEmail] = useState('');
  const allowed = useQuery(allowedEmailsQuery);
  const add = useSave(allowedEmailService.add, [KEYS.allowedEmails]);

  const handleAdd = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    return withNotice(onNotice, 'Failed to add this address', async () => {
      const added = await add.mutateAsync(email);
      setEmail('');
      return added.signedUp
        ? `${added.email} already has an account.`
        : `${added.email} can sign up now. Tell them, because we don’t email them.`;
    });
  };

  return (
    <section aria-labelledby="let-someone-join" className="space-y-4 pt-4">
      <div>
        <h2 id="let-someone-join" className={SECTION_TITLE}>Let someone else join</h2>
        <p className="text-mauve">People with a college email can sign up by themselves. Add anyone else, student or mentor, here.</p>
      </div>
      <form onSubmit={handleAdd} className="flex flex-wrap items-end gap-3">
        <div className="flex-1 basis-56">
          <Field label="Email address to add">
            <input
              type="email"
              required
              maxLength={255}
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className={INPUT_CLASS}
            />
          </Field>
        </div>
        <button type="submit" disabled={add.isPending} className={MAIN_BUTTON}>Add</button>
      </form>
      <Loaded query={allowed} what="the addresses you added">
        {(addresses) => addresses.length === 0
          ? <p className="text-mauve">You haven’t added anyone yet.</p>
          : (
            <ul className={LIST_CARD}>
              {addresses.map((address) => (
                <AllowedEmailRow key={address.allowedEmailId} allowed={address} onNotice={onNotice} />
              ))}
            </ul>
          )}
      </Loaded>
    </section>
  );
}

export default LetSomeoneJoin;
