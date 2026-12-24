import type { SubmitEvent } from 'react';
import { useNavigate } from 'react-router';
import { post, takeReturnPath } from './api';
import { Field } from './Field';
import { useAction } from './useAction';

const TRY_AGAIN = 'Não deu para entrar agora. Tente de novo.';

export function LoginPage() {
  const navigate = useNavigate();
  const { running, error, run } = useAction();

  async function login(form: FormData) {
    const response = await post(
      '/api/login',
      new URLSearchParams({
        username: String(form.get('username')),
        password: String(form.get('password')),
      }),
    );
    switch (response.status) {
      case 204:
        navigate(takeReturnPath(), { replace: true });
        return;
      case 401:
        return 'Usuário ou senha incorretos.';
      case 429:
        return 'Muitas tentativas. Espere 15 minutos ou peça um link novo.';
      default:
        return TRY_AGAIN;
    }
  }

  function submit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    run(() => login(form), TRY_AGAIN);
  }

  return (
    <main className="mx-auto max-w-sm px-5 pt-[18vh] pb-10">
      <h1 className="mb-8 text-3xl font-bold">Papagaio</h1>
      <form onSubmit={submit} className="grid gap-5">
        <Field label="Usuário" name="username" autoComplete="username" spellCheck={false} />
        <Field label="Senha" name="password" type="password" autoComplete="current-password" />
        <p role="alert" className="font-medium empty:hidden">
          {error}
        </p>
        <button disabled={running} className="button-main">
          {running ? 'Entrando…' : 'Entrar'}
        </button>
      </form>
    </main>
  );
}
