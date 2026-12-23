import { DANGER_BUTTON, MAIN_BUTTON, QUIET_BUTTON } from '../utils/styles';

interface FormActionsProps {
  save: string;
  disabled: boolean;
  onBack: () => void;
  danger?: boolean;
}

function FormActions({ save, disabled, onBack, danger = false }: FormActionsProps) {
  return (
    <div className="flex flex-wrap gap-2">
      <button type="button" onClick={onBack} className={QUIET_BUTTON}>
        Back
      </button>
      <button type="submit" disabled={disabled} className={danger ? DANGER_BUTTON : MAIN_BUTTON}>
        {save}
      </button>
    </div>
  );
}

export default FormActions;
