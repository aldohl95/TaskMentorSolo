import type { UseQueryResult } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import getErrorMessage from '../utils/errorMessage';
import { isRefused } from '../utils/refused';
import Loaded from './Loaded';

interface PreviewOutcomeProps<T> {
  preview: UseQueryResult<T>;
  what: string;
  children: (data: T) => ReactNode;
}

function PreviewOutcome<T>({ preview, what, children }: PreviewOutcomeProps<T>) {
  if (isRefused(preview.error)) {
    return <p role="alert" className="p-3 rounded bg-red-50 text-red-800">{getErrorMessage(preview.error)}</p>;
  }
  return <Loaded query={preview} what={what}>{children}</Loaded>;
}

export default PreviewOutcome;
