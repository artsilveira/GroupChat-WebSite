import { type InputHTMLAttributes, useId } from 'react';

type Props = { label: string; hint?: string } & InputHTMLAttributes<HTMLInputElement>;

export function Field({ label, hint, ...input }: Props) {
  const hintId = useId();
  return (
    <div className="grid gap-1.5">
      <label className="grid gap-1.5 font-medium">
        {label}
        <input
          required
          autoCapitalize="none"
          aria-describedby={hint && hintId}
          className="rounded-xl border border-muted bg-surface px-3.5 py-3 font-normal"
          {...input}
        />
      </label>
      {hint && (
        <p id={hintId} className="text-sm text-muted">
          {hint}
        </p>
      )}
    </div>
  );
}
