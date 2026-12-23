import { useSyncExternalStore } from 'react';

const QUERY = '(min-width: 1024px)';

const query = () => (typeof window.matchMedia === 'function' ? window.matchMedia(QUERY) : null);

const subscribe = (onChange: () => void) => {
  const list = query();
  list?.addEventListener('change', onChange);
  return () => list?.removeEventListener('change', onChange);
};

export default function useWide() {
  return useSyncExternalStore(subscribe, () => query()?.matches ?? false);
}
