import type { FormEvent } from 'react';
import { INPUT_CLASS } from '../utils/inputClass';
import Field from './Field';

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
    <form onSubmit={handleSubmit} className="space-y-2 pt-2">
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
      <div className="flex gap-2">
        <button
          type="button"
          onClick={onBack}
          className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300"
        >
          Back
        </button>
        <button
          type="submit"
          disabled={saving}
          className="px-4 py-2 bg-red-600 text-white rounded-md hover:bg-red-700 disabled:opacity-50"
        >
          {submitLabel}
        </button>
      </div>
    </form>
  );
}

export default ReasonForm;
