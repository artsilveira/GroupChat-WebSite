import { type InputHTMLAttributes, type SubmitEvent, useState } from 'react';
import { useNavigate } from 'react-router';
import { post } from './api';

const TRY_AGAIN = 'Não deu para entrar agora. Tente de novo.';

export function LoginPage() {
  const navigate = useNavigate();
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');

  async function login(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setSending(true);
    setError('');
    try {
      const response = await post(
        '/api/login',
        new URLSearchParams({
          username: String(form.get('username')),
          password: String(form.get('password')),
        }),
      );
      if (response.ok) {
        navigate('/', { replace: true });
        return;
      }
      setError(response.status === 401 ? 'Usuário ou senha incorretos.' : TRY_AGAIN);
    } catch {
      setError(TRY_AGAIN);
    }
    setSending(false);
  }

  return (
    <main className="mx-auto max-w-sm px-5 pt-[18vh] pb-10">
      <h1 className="mb-8 text-3xl font-bold">Papagaio</h1>
      <form onSubmit={login} className="grid gap-5">
        <Field label="Usuário" name="username" autoComplete="username" spellCheck={false} />
        <Field label="Senha" name="password" type="password" autoComplete="current-password" />
        <p role="alert" className="font-medium empty:hidden">
          {error}
        </p>
        <button
          disabled={sending}
          className="rounded-xl bg-accent px-4 py-3 font-semibold text-on-accent disabled:opacity-70"
        >
          {sending ? 'Entrando…' : 'Entrar'}
        </button>
      </form>
    </main>
  );
}

function Field({ label, ...input }: { label: string } & InputHTMLAttributes<HTMLInputElement>) {
  return (
    <label className="grid gap-1.5 font-medium">
      {label}
      <input
        required
        autoCapitalize="none"
        className="rounded-xl border border-muted bg-surface px-3.5 py-3 font-normal"
        {...input}
      />
    </label>
  );
}
