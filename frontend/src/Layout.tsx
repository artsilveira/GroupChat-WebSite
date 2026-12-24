import { useEffect, useState } from 'react';
import { NavLink, Outlet } from 'react-router';
import { get } from './api';

/** Quem está conectado. As páginas dentro do Layout recebem com `useOutletContext<Me>()`. */
export type Me = { displayName: string; admin: boolean };

export const LOAD_FAILED = 'Não deu para carregar a página. Recarregue para tentar de novo.';
export const GONE = 'Isto não está mais aqui.';

const NAV_LINK =
  'px-3 py-4 font-medium text-muted aria-[current=page]:font-bold aria-[current=page]:text-ink';

export function Layout() {
  const [me, setMe] = useState<Me>();
  const [error, setError] = useState('');

  useEffect(() => {
    get<Me>('/api/me')
      .then(setMe)
      .catch(() => setError(LOAD_FAILED));
  }, []);

  return (
    <div className="mx-auto flex min-h-dvh max-w-sm flex-col">
      <main className="grow px-5 pt-7 pb-10">
        {me && <Outlet context={me} />}
        <p role="alert" className="empty:hidden">
          {error}
        </p>
      </main>
      <nav className="sticky bottom-0 flex items-center justify-around border-t border-line bg-page">
        <NavLink to="/" className={NAV_LINK}>
          Início
        </NavLink>
        <NavLink to="/historia" className={NAV_LINK}>
          História
        </NavLink>
        <NavLink
          to="/criar"
          aria-label="Criar"
          className="grid size-11 place-items-center rounded-full bg-accent text-2xl leading-none text-on-accent"
        >
          +
        </NavLink>
        <NavLink to="/pessoas" className={NAV_LINK}>
          Pessoas
        </NavLink>
      </nav>
    </div>
  );
}
