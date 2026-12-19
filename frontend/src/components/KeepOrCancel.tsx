import { INPUT_CLASS } from '../utils/inputClass';
import Field from './Field';

interface KeepOrCancelProps {
  name: string;
  question: string;
  except?: string;
  cancelling: boolean;
  onChoose: (cancelling: boolean) => void;
  reason: string;
  onReason: (reason: string) => void;
}

function KeepOrCancel({ name, question, except, cancelling, onChoose, reason, onReason }: KeepOrCancelProps) {
  return (
    <>
      <fieldset className="space-y-1">
        <legend className="font-semibold">{question}</legend>
        <label className="flex items-center gap-2">
          <input type="radio" name={name} checked={!cancelling} onChange={() => onChoose(false)} />
          <span>Keep them, and only stop new ones</span>
        </label>
        <label className="flex items-center gap-2">
          <input type="radio" name={name} checked={cancelling} onChange={() => onChoose(true)} />
          <span>Cancel them{except && `, except ${except}`}</span>
        </label>
      </fieldset>
      {cancelling && (
        <Field label="Reason (your students will read this) *">
          <textarea
            rows={3}
            required
            maxLength={500}
            value={reason}
            onChange={(e) => onReason(e.target.value)}
            className={INPUT_CLASS}
          />
        </Field>
      )}
    </>
  );
}

export default KeepOrCancel;
