import { type SubmitEvent, useEffect, useState } from 'react';
import { create, get, remove } from './api';
import { Field } from './Field';
import { NewLink } from './NewLink';
import { useAction } from './useAction';

type Invite = { id: string; name: string; expiresAt: string };

const FAILED = 'Não deu certo agora. Recarregue a página e tente de novo.';

const day = new Intl.DateTimeFormat('pt-BR', { day: 'numeric', month: 'long' });

/** Só para o administrador. */
export function Invites() {
  const [invites, setInvites] = useState<Invite[]>([]);
  const [newLink, setNewLink] = useState<{ name: string; token: string }>();
  const { running, error, run } = useAction();

  async function load() {
    setInvites(await get<Invite[]>('/api/admin/invites'));
  }

  useEffect(() => {
    run(load, FAILED);
  }, []);

  function invite(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    const name = String(new FormData(form).get('name')).trim();
    run(async () => {
      const { token } = await create<{ token: string }>(
        '/api/admin/invites',
        new URLSearchParams({ name }),
      );
      setNewLink({ name, token });
      form.reset();
      await load();
    }, FAILED);
  }

  function cancel({ id, name }: Invite) {
    run(async () => {
      await remove(`/api/admin/invites/${id}`);
      if (newLink?.name === name) {
        setNewLink(undefined);
      }
      await load();
    }, FAILED);
  }

  return (
    <section className="mt-10 grid gap-4">
      <h2 className="text-lg font-semibold">Convidar alguém</h2>
      <form onSubmit={invite} className="grid gap-3">
        <Field label="Nome" name="name" autoCapitalize="words" autoComplete="off" maxLength={40} />
        <button disabled={running} className="button-plain">
          Convidar
        </button>
      </form>
      <p role="alert" className="font-medium empty:hidden">
        {error}
      </p>
      {newLink && <NewLink key={newLink.token} {...newLink} />}
      {invites.length > 0 && (
        <>
          <h2 className="mt-6 text-lg font-semibold">Convites abertos</h2>
          <ul>
            {invites.map((invite) => (
              <li
                key={invite.id}
                className="flex items-center justify-between gap-4 border-b border-line py-2"
              >
                <div className="min-w-0">
                  <p className="font-medium break-words">{invite.name}</p>
                  <p className="text-sm text-muted">{describeDeadline(invite.expiresAt)}</p>
                </div>
                <button
                  disabled={running}
                  onClick={() => cancel(invite)}
                  aria-label={`Cancelar o convite de ${invite.name}`}
                  className="button-link"
                >
                  Cancelar
                </button>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  );
}

function describeDeadline(expiresAt: string) {
  const deadline = new Date(expiresAt);
  return `${deadline > new Date() ? 'Vale até' : 'Venceu em'} ${day.format(deadline)}`;
}
