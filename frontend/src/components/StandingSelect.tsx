import { StandingSchema, type Standing } from '../api/schemas.ts';
import { INPUT_CLASS } from '../utils/inputClass';
import { STANDING_LABEL } from '../utils/standing';
import Field from './Field';

interface StandingSelectProps {
  label: string;
  value: Standing | '';
  onChange: (standing: Standing) => void;
}

function StandingSelect({ label, value, onChange }: StandingSelectProps) {
  return (
    <Field label={label}>
      <select
        required
        value={value}
        onChange={(e) => {
          const chosen = StandingSchema.safeParse(e.target.value);
          if (chosen.success) onChange(chosen.data);
        }}
        className={INPUT_CLASS}
      >
        {value === '' && <option value="" disabled>Choose one</option>}
        {StandingSchema.options.map((standing) => (
          <option key={standing} value={standing}>
            {standing === 'STUDENT' ? 'Student (shown as Peer)' : STANDING_LABEL[standing]}
          </option>
        ))}
      </select>
    </Field>
  );
}

export default StandingSelect;
