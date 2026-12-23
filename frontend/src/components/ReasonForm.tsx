import type { FormEvent } from 'react';
import { INPUT_CLASS } from '../utils/inputClass';
import Field from './Field';
import { DANGER_BUTTON, QUIET_BUTTON } from '../utils/styles';

interface ReasonFormProps {
  label?: string;
  reason: string;
  submitLabel: string;
  saving: boolean;
  onChange: (reason: string) => void;
  onBack: () => void;
  onSubmit: () => void;
}

function ReasonForm({
  label = 'Reason (the mentor will read this) *',
  reason,
  submitLabel,
  saving,
  onChange,
  onBack,
  onSubmit
}: ReasonFormProps) {
  const handleSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    onSubmit();
  };

  return (
    <form onSubmit={handleSubmit} className="space-y-3">
      <Field label={label}>
        <textarea
          rows={3}
          required
          maxLength={500}
          value={reason}
          onChange={(e) => onChange(e.target.value)}
          className={INPUT_CLASS}
        />
      </Field>
      <div className="flex flex-wrap gap-2.5">
        <button
          type="button"
          onClick={onBack}
          className={QUIET_BUTTON}
        >
          Back
        </button>
        <button
          type="submit"
          disabled={saving}
          className={DANGER_BUTTON}
        >
          {submitLabel}
        </button>
      </div>
    </form>
  );
}

export default ReasonForm;
