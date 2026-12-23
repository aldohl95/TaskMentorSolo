import { useEffect } from 'react';

export default function useReloadWhenPassed(moments: string[], now: number, reload: () => unknown) {
  const passed = Math.max(0, ...moments.map((moment) => Date.parse(moment)).filter((moment) => moment <= now));
  useEffect(() => {
    if (passed) reload();
  }, [passed, reload]);
}
