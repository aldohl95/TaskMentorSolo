import type { ReactNode } from 'react';

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <label className="block font-semibold">
      <span className="block mb-1.5">{label}</span>
      {children}
    </label>
  );
}

export default Field;
