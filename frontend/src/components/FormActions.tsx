interface FormActionsProps {
  save: string;
  disabled: boolean;
  onBack: () => void;
  danger?: boolean;
}

function FormActions({ save, disabled, onBack, danger = false }: FormActionsProps) {
  const color = danger ? 'bg-red-600 hover:bg-red-700' : 'bg-indigo-600 hover:bg-indigo-700';
  return (
    <div className="flex gap-2">
      <button type="button" onClick={onBack} className="px-4 py-2 bg-gray-200 text-gray-800 rounded-md hover:bg-gray-300">
        Back
      </button>
      <button type="submit" disabled={disabled} className={`px-4 py-2 text-white rounded-md disabled:opacity-50 ${color}`}>
        {save}
      </button>
    </div>
  );
}

export default FormActions;
