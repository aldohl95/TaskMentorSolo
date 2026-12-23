import { useState, type FormEvent } from 'react';
import getErrorMessage from '../utils/errorMessage';
import { INPUT_CLASS } from '../utils/inputClass';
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
  onConfirm: (reason: string) => Promise<void>;
  onClose: () => void;
}

function ConfirmDialog({ title, text, confirm, keep, failure, reason, onConfirm, onClose }: ConfirmDialogProps) {
  const [typed, setTyped] = useState('');
  const [error, setError] = useState('');
  const [saving, setSaving] = useState(false);

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    setError('');
    setSaving(true);
    try {
      await onConfirm(typed.trim());
    } catch (err) {
      setError(getErrorMessage(err, failure));
      setSaving(false);
      return;
    }
    onClose();
  };

  return (
    <Dialog title={title} onClose={onClose}>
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
          <button type="button" onClick={onClose} className={QUIET_BUTTON}>{keep}</button>
          <button type="submit" disabled={saving} className={DANGER_BUTTON}>{confirm}</button>
        </div>
      </form>
    </Dialog>
  );
}

export default ConfirmDialog;
