import { useEffect, useState } from 'react';
import { useOutletContext } from 'react-router';
import { create, get, remove } from './api';
import { Invites } from './Invites';
import { LOAD_FAILED, type Me } from './Layout';
import { NewLink } from './NewLink';
import { useAction } from './useAction';

export type Person = { id: string; displayName: string; admin: boolean };

const FAILED = 'Não deu certo agora. Tente de novo.';

export function PeoplePage() {
  const me = useOutletContext<Me>();
  const [people, setPeople] = useState<Person[]>([]);
  const [error, setError] = useState('');

  function load() {
    get<Person[]>('/api/members')
      .then(setPeople)
      .catch(() => setError(LOAD_FAILED));
  }

  useEffect(load, []);

  return (
    <>
      <h1 className="text-2xl font-bold">Pessoas</h1>
      <p role="alert" className="mt-4 empty:hidden">
        {error}
      </p>
      <ul className="mt-4">
        {people.map((person) => (
          <li key={person.id} className="border-b border-line py-2">
            {me.admin ? (
              <ManagedPerson person={person} onRemoved={load} />
            ) : (
              <p className="py-2 text-lg font-medium break-words">{person.displayName}</p>
            )}
          </li>
        ))}
      </ul>
      {me.admin && <Invites />}
    </>
  );
}

function ManagedPerson({ person, onRemoved }: { person: Person; onRemoved: () => void }) {
  const [open, setOpen] = useState(false);
  const [token, setToken] = useState('');
  const { running, error, run } = useAction();
  const name = person.displayName;
  const path = `/api/admin/members/${person.id}`;

  async function createLink() {
    const link = await create<{ token: string }>(`${path}/new-password`);
    setToken(link.token);
  }

  async function removeFromGroup() {
    const question =
      `Remover ${name} do grupo? ${name} perde o acesso na hora.` +
      ' O que já publicou continua no site.';
    if (window.confirm(question)) {
      await remove(path);
      onRemoved();
    }
  }

  return (
    <>
      <div className="flex items-center justify-between gap-4">
        <p className="min-w-0 text-lg font-medium break-words">{name}</p>
        <button
          aria-expanded={open}
          aria-label={`Opções de ${name}`}
          onClick={() => setOpen(!open)}
          className="button-link"
        >
          Opções
        </button>
      </div>
      {open && (
        <div className="grid gap-3 pt-1 pb-3">
          <div className="flex flex-wrap gap-x-6">
            <button
              disabled={running}
              onClick={() => run(createLink, FAILED)}
              className="button-link"
            >
              Novo link de senha
            </button>
            {/* O administrador não pode sair: ninguém mais convidaria nem recuperaria senhas. */}
            {!person.admin && (
              <button
                disabled={running}
                onClick={() => run(removeFromGroup, FAILED)}
                className="button-link"
              >
                Remover do grupo
              </button>
            )}
          </div>
          <p role="alert" className="font-medium empty:hidden">
            {error}
          </p>
          {token && <NewLink key={token} name={name} token={token} />}
        </div>
      )}
    </>
  );
}
