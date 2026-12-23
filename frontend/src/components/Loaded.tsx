import type { UseQueryResult } from '@tanstack/react-query';
import type { ReactNode } from 'react';
import { BAD_NOTICE, MAIN_BUTTON } from '../utils/styles';

interface LoadedProps<T> {
  query: UseQueryResult<T>;
  what: string;
  children: (data: T) => ReactNode;
}

function Loaded<T>({ query, what, children }: LoadedProps<T>) {
  const { data, isError, refetch } = query;
  const nothingToShow = data === undefined || (isError && Array.isArray(data) && data.length === 0);
  return (
    <>
      {isError && (
        <div role="alert" className={`mb-4 ${BAD_NOTICE}`}>
          <p className="mb-3">
            {nothingToShow
              ? `We couldn't load ${what}.`
              : `We couldn't refresh ${what}, so this may be out of date.`}
          </p>
          <button
            type="button"
            onClick={() => refetch()}
            className={MAIN_BUTTON}
          >
            Try again
          </button>
        </div>
      )}
      {!isError && nothingToShow && <p className="text-mauve">Loading...</p>}
      {!nothingToShow && children(data)}
    </>
  );
}

export default Loaded;
