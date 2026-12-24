import type { ReactNode } from 'react';

type Props = {
  name: string;
  checked: boolean;
  onChoose: () => void;
  title: string;
  children: ReactNode;
};

/** Uma entre poucas escolhas, com a explicação dela. */
export function Choice({ name, checked, onChoose, title, children }: Props) {
  return (
    <label className="flex cursor-pointer gap-3 rounded-xl border-2 border-line bg-surface px-3.5 py-3 has-checked:border-accent">
      <input
        type="radio"
        name={name}
        checked={checked}
        onChange={onChoose}
        className="mt-1 size-4 shrink-0 accent-accent"
      />
      <span>
        <span className="block font-semibold">{title}</span>
        <span className="text-sm text-muted">{children}</span>
      </span>
    </label>
  );
}
