import { type SubmitEvent, useEffect, useState } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { post } from './api';
import { checkPassword, checkUsername } from './credentials';
import { Field } from './Field';
import { useAction } from './useAction';

/** Em um convite, `username` é nulo, porque a pessoa ainda vai escolher. */
type Recipient = { name: string; username: string | null };

const INVALID_LINK = 'Este link não vale mais. Peça outro a quem te enviou.';
const CHECK_FAILED = 'Não deu para abrir o link agora. Recarregue para tentar de novo.';
const TRY_AGAIN = 'Não deu para entrar agora. Tente de novo.';

/** O código fica depois do "#", a parte do endereço que o navegador não envia a ninguém. */
export function AccessPage() {
  const token = useLocation().hash.slice(1);
  return (
    <main className="mx-auto max-w-sm px-5 pt-[10vh] pb-10">
      {token ? <Access key={token} token={token} /> : <p>Abra de novo o link que você recebeu.</p>}
    </main>
  );
}

function Access({ token }: { token: string }) {
  const navigate = useNavigate();
  const [recipient, setRecipient] = useState<Recipient>();
  const [unavailable, setUnavailable] = useState('');
  const { running, error, run } = useAction();

  useEffect(() => {
    async function check() {
      const response = await post('/api/access-links/check', new URLSearchParams({ token }));
      if (response.ok) {
        setRecipient(await response.json());
      } else {
        setUnavailable(response.status === 404 ? INVALID_LINK : CHECK_FAILED);
      }
    }
    check().catch(() => setUnavailable(CHECK_FAILED));
  }, [token]);

  if (unavailable) {
    return <p role="alert">{unavailable}</p>;
  }
  if (!recipient) {
    return null;
  }
  const { name, username } = recipient;
  const isInvite = username === null;
  const submitLabel = isInvite ? 'Entrar no Papagaio' : 'Salvar e entrar';

  async function enter(form: HTMLFormElement) {
    const data = new FormData(form);
    const credentials = {
      username: String(data.get('username')).trim(),
      password: String(data.get('password')),
    };
    const response = await post(
      '/api/access-links/use',
      new URLSearchParams({ token, ...credentials }),
    );
    switch (response.status) {
      case 204:
        break;
      case 404:
        setUnavailable(INVALID_LINK);
        return;
      case 409:
        // O aviso aparece no próprio campo e sai quando a pessoa muda o usuário.
        form
          .querySelector<HTMLInputElement>('[name=username]')!
          .setCustomValidity('Esse usuário já existe. Escolha outro.');
        form.reportValidity();
        return;
      default:
        return TRY_AGAIN;
    }
    // Daqui em diante o link já foi gasto. Se o login falhar, a pessoa entra pela página normal.
    const loggedIn = await post('/api/login', new URLSearchParams(credentials)).then(
      (login) => login.ok,
      () => false,
    );
    // Trocar o endereço tira o código da barra e do botão de voltar.
    navigate(loggedIn ? '/' : '/entrar', { replace: true });
  }

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = event.currentTarget;
    run(() => enter(form), TRY_AGAIN);
  }

  return (
    <>
      <h1 className="text-3xl font-bold break-words">Oi, {name}</h1>
      {!isInvite && (
        <p className="mt-2">
          Seu usuário é <b>{username}</b>.
        </p>
      )}
      <form onSubmit={submit} className="mt-8 grid gap-6">
        {isInvite ? (
          <Field
            label="Crie um usuário"
            hint="Letras sem acento, números, ponto, hífen ou sublinhado."
            check={checkUsername}
            name="username"
            autoComplete="username"
            spellCheck={false}
          />
        ) : (
          // Escondido, para o celular guardar a senha nova junto com o usuário certo.
          <input hidden readOnly name="username" autoComplete="username" value={username} />
        )}
        <Field
          label={isInvite ? 'Crie uma senha' : 'Crie uma senha nova'}
          hint="Pelo menos 12 caracteres. Uma frase curta funciona bem."
          check={checkPassword}
          name="password"
          type="password"
          autoComplete="new-password"
        />
        {isInvite && (
          <div className="grid gap-3 text-muted">
            <p>
              <b className="text-ink">Votos secretos</b> não aparecem para ninguém no site, mas quem
              administra o banco de dados conseguiria ver.
            </p>
            <p>
              <b className="text-ink">O que você apagar</b> some do site na hora, mas continua nos
              backups por até 30 dias, ou mais nas cópias mensais.
            </p>
          </div>
        )}
        <p role="alert" className="font-medium empty:hidden">
          {error}
        </p>
        <button disabled={running} className="button-main">
          {running ? 'Entrando…' : submitLabel}
        </button>
      </form>
    </>
  );
}
