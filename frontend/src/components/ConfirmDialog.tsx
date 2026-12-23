import { useEffect, useRef, useState, type FormEvent } from 'react';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
import type { Notify } from '../utils/notice';
import { BAD_NOTICE, DANGER_BUTTON, QUIET_BUTTON } from '../utils/styles';
import Dialog from './Dialog';
import Field from './Field';

interface ConfirmDialogProps {
  title: string;
  text: string;
  confirm: string;
  keep: string;
  failure: string;
  reason?: { label: string; required: boolean };
  onConfirm: (reason: string) => Promise<string>;
  onNotice: Notify;
  onClose: () => void;
}

function ConfirmDialog({ title, text, confirm, keep, failure, reason, onConfirm, onNotice, onClose }: ConfirmDialogProps) {
  const [typed, setTyped] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);
  const unread = useRef('');
  const tellPage = useRef(onNotice);

  useEffect(() => {
    tellPage.current = onNotice;
  }, [onNotice]);

  useEffect(
    () => () => {
      if (unread.current) tellPage.current({ kind: 'error', text: unread.current });
    },
    []
  );

  const close = () => {
    unread.current = '';
    onClose();
  };

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    unread.current = '';
    setError('');
    setSaving(true);
    try {
      onNotice({ kind: 'success', text: await onConfirm(typed.trim()) });
      onClose();
    } catch (err) {
      unread.current = getErrorMessage(err, failure);
      setError(unread.current);
      setSaving(false);
    }
  };

  return (
    <Dialog title={title} busy={saving} onClose={close}>
      <form onSubmit={handleSubmit} className="space-y-5">
        {error && <div role="alert" className={BAD_NOTICE}>{error}</div>}
        <p>{text}</p>
        {reason && (
          <Field label={reason.label}>
            <textarea
              rows={3}
              required={reason.required}
              maxLength={500}
              value={typed}
              onChange={(e) => setTyped(e.target.value)}
              className={INPUT_CLASS}
            />
          </Field>
        )}
        <div className="flex flex-wrap justify-end gap-3">
          <button type="button" onClick={close} disabled={saving} className={QUIET_BUTTON}>{keep}</button>
          <button type="submit" disabled={saving} className={DANGER_BUTTON}>{confirm}</button>
        </div>
      </form>
    </Dialog>
  );
}

export default ConfirmDialog;
