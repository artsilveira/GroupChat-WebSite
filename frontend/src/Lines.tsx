import type { ReactNode } from 'react';
import { Link } from 'react-router';

/** Uma lista de frases e enquetes, uma por linha. */
export function Lines({ children }: { children: ReactNode }) {
  return <ul>{children}</ul>;
}

type Props = {
  to: string;
  /** A pergunta de uma enquete. */
  title?: string;
  quote?: string | null;
  children?: ReactNode;
};

export function Line({ to, title, quote, children }: Props) {
  return (
    <li className="border-b border-line last:border-0">
      <Link to={to} className="block py-3 wrap-anywhere">
        {title && <span className="block font-medium">{title}</span>}
        {quote && <span className="block font-voice text-xl leading-snug">“{quote}”</span>}
        <span className="text-sm text-muted">{children}</span>
      </Link>
    </li>
  );
}
