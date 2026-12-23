import type { ReactNode } from 'react';
import LoadFailed from './LoadFailed';

interface LoadedProps<T> {
  query: { data: T | undefined; isError: boolean; refetch: () => unknown };
  what: string;
  children: (data: T) => ReactNode;
}

function Loaded<T>({ query, what, children }: LoadedProps<T>) {
  const { data, isError, refetch } = query;
  const nothingToShow = data === undefined || (isError && Array.isArray(data) && data.length === 0);
  return (
    <>
      {isError && (
        <div className="mb-4">
          <LoadFailed
            message={nothingToShow
              ? `We couldn't load ${what}.`
              : `We couldn't refresh ${what}, so this may be out of date.`}
            onRetry={() => refetch()}
          />
        </div>
      )}
      {!isError && nothingToShow && <p className="text-mauve">Loading...</p>}
      {!nothingToShow && children(data)}
    </>
  );
}

export default Loaded;
