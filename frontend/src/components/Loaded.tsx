import type { UseQueryResult } from '@tanstack/react-query';
import type { ReactNode } from 'react';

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
        <div role="alert" className="mb-4 p-4 rounded bg-red-50 text-red-800">
          <p className="mb-3">
            {nothingToShow
              ? `We couldn't load ${what}.`
              : `We couldn't refresh ${what}, so this may be out of date.`}
          </p>
          <button
            type="button"
            onClick={() => refetch()}
            className="px-4 py-2 bg-indigo-600 text-white rounded-md hover:bg-indigo-700"
          >
            Try again
          </button>
        </div>
      )}
      {!isError && nothingToShow && <p className="text-gray-600">Loading...</p>}
      {!nothingToShow && children(data)}
    </>
  );
}

export default Loaded;
