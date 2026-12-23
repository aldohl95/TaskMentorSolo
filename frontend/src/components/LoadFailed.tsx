import { BAD_NOTICE, MAIN_BUTTON } from '../utils/styles';

interface LoadFailedProps {
  message: string;
  onRetry: (button: HTMLButtonElement) => void;
}

function LoadFailed({ message, onRetry }: LoadFailedProps) {
  return (
    <div role="alert" className={BAD_NOTICE}>
      <p className="mb-3">{message}</p>
      <button type="button" onClick={(e) => onRetry(e.currentTarget)} className={MAIN_BUTTON}>Try again</button>
    </div>
  );
}

export default LoadFailed;
